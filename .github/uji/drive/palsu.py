#!/usr/bin/env python3
"""Server Google Drive tiruan (appDataFolder) untuk menguji DriveStore tanpa akun Google.

Meniru bagian API yang dipakai WInote: daftar berkas (berhalaman), unggah multipart dan resumable (potongan,
status 308, tanya status), unduh alt=media dengan Range, hapus, about, tokeninfo. Gangguan disisipkan sekali-sekali:
401 untuk token lama, 429 di daftar pertama, 503 di satu potongan, sambungan putus di tengah potongan unggahan, dan
sambungan putus di tengah unduhan besar.
"""
import hashlib, json, re, sys, threading, time, uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

files = {}      # id -> dict(name, data, modified)
sessions = {}   # sid -> dict(name, existing, total, data)
faults = {"list429": 1, "chunk503": 1, "chunkdrop": 1, "downdrop": 1}
lock = threading.Lock()
log = []

def meta(fid):
    f = files[fid]
    return {"id": fid, "name": f["name"], "md5Checksum": hashlib.md5(f["data"]).hexdigest(), "size": str(len(f["data"])),
            "modifiedTime": time.strftime("%Y-%m-%dT%H:%M:%S.000Z", time.gmtime(f["modified"]))}

class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def send(self, code, obj=None, headers=None, raw=None):
        body = raw if raw is not None else (json.dumps(obj).encode() if obj is not None else b"")
        self.send_response(code)
        for k, v in (headers or {}).items():
            self.send_header(k, v)
        if obj is not None:
            self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def body(self):
        n = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(n) if n else b""

    def authed(self):
        a = self.headers.get("Authorization", "")
        if a == "Bearer baru":
            return True
        self.body()
        self.send(401, {"error": {"code": 401, "message": "Invalid Credentials"}})
        return False

    def route(self, method):
        u = urlparse(self.path)
        q = {k: v[0] for k, v in parse_qs(u.query).items()}
        p = u.path
        log.append(f"{method} {p} {q.get('uploadType','')}")
        if p == "/tokeninfo":
            return self.send(200, {"azp": "123456789012-abcdef.apps.googleusercontent.com", "scope": "drive.appdata"})
        if p.startswith("/upload/session/"):
            return self.chunk(method, p.rsplit("/", 1)[1])
        if not self.authed():
            return
        if p == "/drive/v3/about":
            return self.send(200, {"user": {"emailAddress": "uji@contoh.id", "displayName": "Uji"}})
        if p == "/drive/v3/files" and method == "GET":
            assert q.get("spaces") == "appDataFolder", q
            with lock:
                if faults["list429"]:
                    faults["list429"] -= 1
                    return self.send(429, {"error": {"code": 429, "message": "Rate Limit Exceeded"}})
                ids = sorted(files)
            start = int(q.get("pageToken", "0"))
            page = ids[start:start + 2]   # halaman kecil supaya halaman berikutnya ikut diuji
            out = {"files": [meta(i) for i in page]}
            if start + 2 < len(ids):
                out["nextPageToken"] = str(start + 2)
            return self.send(200, out)
        m = re.fullmatch(r"/drive/v3/files/([^/]+)", p)
        if m and method == "DELETE":
            with lock:
                files.pop(m.group(1), None)
            return self.send(204)
        if m and method == "GET" and q.get("alt") == "media":
            return self.download(m.group(1))
        m = re.fullmatch(r"/upload/drive/v3/files(?:/([^/]+))?", p)
        if m and q.get("uploadType") == "multipart":
            return self.multipart(m.group(1))
        if m and q.get("uploadType") == "resumable":
            md = json.loads(self.body() or b"{}")
            existing = m.group(1)
            if existing is None:
                assert md.get("parents") == ["appDataFolder"], md
            else:
                assert "parents" not in md, md
            sid = uuid.uuid4().hex
            sessions[sid] = {"name": md.get("name"), "existing": existing,
                             "total": int(self.headers["X-Upload-Content-Length"]), "data": bytearray()}
            port = self.server.server_address[1]
            return self.send(200, headers={"Location": f"http://127.0.0.1:{port}/upload/session/{sid}"})
        self.body()
        self.send(404, {"error": {"code": 404, "message": "tidak ada " + p}})

    def multipart(self, existing):
        ct = self.headers["Content-Type"]
        assert ct.startswith("multipart/related"), ct
        b = re.search(r'boundary="?([^";]+)"?', ct).group(1).encode()
        parts = [x for x in self.body().split(b"--" + b) if x.strip() not in (b"", b"--")]
        def content(x):
            return x.split(b"\r\n\r\n", 1)[1].rsplit(b"\r\n", 1)[0]
        md = json.loads(content(parts[0]))
        data = content(parts[1])
        with lock:
            fid = existing or uuid.uuid4().hex[:12]
            if existing is None:
                assert md.get("parents") == ["appDataFolder"], md
            name = md.get("name") or files[fid]["name"]
            files[fid] = {"name": name, "data": bytes(data), "modified": time.time()}
            return self.send(200, meta(fid))

    def chunk(self, method, sid):
        assert method == "PUT"
        s = sessions.get(sid)
        if s is None:
            self.body()
            return self.send(404, {"error": {"code": 404, "message": "sesi tidak ada"}})
        cr = self.headers.get("Content-Range", "")
        n = int(self.headers.get("Content-Length") or 0)
        m = re.fullmatch(r"bytes \*/(\d+)", cr)
        if m:  # tanya status
            self.rfile.read(n)
            return self.reply_status(sid)
        a, z, total = map(int, re.fullmatch(r"bytes (\d+)-(\d+)/(\d+)", cr).groups())
        assert n == z - a + 1, (n, cr)
        assert total == s["total"]
        with lock:
            drop = faults["chunkdrop"] and a > 0
            busy = not drop and faults["chunk503"] and a > 0
            if drop: faults["chunkdrop"] -= 1
            if busy: faults["chunk503"] -= 1
        if drop:
            # Sambungan putus setelah sebagian potongan diterima; Drive menyimpan kelipatan 256 KB.
            got = self.rfile.read(n // 2)
            keep = (len(got) // (256 * 1024)) * (256 * 1024)
            if a == len(s["data"]):
                s["data"] += got[:keep]
            log.append(f"putus setelah {len(got)} byte, disimpan {keep}")
            self.close_connection = True
            self.connection.shutdown(2)
            return
        data = self.rfile.read(n)
        if busy:
            return self.send(503, {"error": {"code": 503, "message": "Backend Error"}})
        if a != len(s["data"]):
            # Potongan tidak menyambung: abaikan, beri tahu posisi yang benar.
            log.append(f"potongan {a} tidak menyambung (ada {len(s['data'])})")
            return self.reply_status(sid)
        s["data"] += data
        return self.reply_status(sid)

    def reply_status(self, sid):
        s = sessions[sid]
        if len(s["data"]) >= s["total"]:
            with lock:
                fid = s["existing"] or uuid.uuid4().hex[:12]
                name = s["name"] or files[fid]["name"]
                files[fid] = {"name": name, "data": bytes(s["data"]), "modified": time.time()}
            return self.send(200, meta(fid))
        h = {"Range": f"bytes=0-{len(s['data']) - 1}"} if s["data"] else {}
        return self.send(308, headers=h)

    def download(self, fid):
        if fid not in files:
            return self.send(404, {"error": {"code": 404, "message": "File not found: " + fid}})
        data = files[fid]["data"]
        rng = self.headers.get("Range")
        start = 0
        if rng:
            start = int(re.fullmatch(r"bytes=(\d+)-", rng).group(1))
        part = data[start:]
        with lock:
            drop = faults["downdrop"] and len(data) > 1024 * 1024 and not rng
            if drop: faults["downdrop"] -= 1
        self.send_response(206 if rng else 200)
        self.send_header("Content-Type", "application/octet-stream")
        self.send_header("Content-Length", str(len(part)))
        if rng:
            self.send_header("Content-Range", f"bytes {start}-{len(data) - 1}/{len(data)}")
        self.end_headers()
        if drop:
            self.wfile.write(part[: len(part) // 3])
            self.wfile.flush()
            log.append(f"unduhan putus setelah {len(part)//3} byte")
            self.close_connection = True
            self.connection.shutdown(2)
            return
        self.wfile.write(part)

    def do_GET(self): self.route("GET")
    def do_POST(self): self.route("POST")
    def do_PUT(self): self.route("PUT")
    def do_PATCH(self): self.route("PATCH")
    def do_DELETE(self): self.route("DELETE")

if __name__ == "__main__":
    srv = ThreadingHTTPServer(("127.0.0.1", int(sys.argv[1])), H)
    def dump():
        while True:
            time.sleep(1)
            with open(sys.argv[2], "w") as f:
                f.write("\n".join(log) + "\n")
                f.write("gangguan tersisa: " + json.dumps(faults) + "\n")
    threading.Thread(target=dump, daemon=True).start()
    srv.serve_forever()
