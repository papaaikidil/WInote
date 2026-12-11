/**
 * Server lisensi WInote (Google Apps Script, terikat ke Google Sheet "Lisensi").
 *
 * Aplikasi mengirim bukti login Google (ID token), kode perangkat, dan nama perangkat. Skrip memeriksa bukti itu ke
 * Google, mencari email di Sheet, mendaftarkan perangkat (maks. sekian per pembeli), lalu menjawab dengan sewa
 * lisensi yang ditandatangani kunci rahasia. Kunci rahasia hanya disimpan di Script properties, tidak pernah di Sheet
 * atau di aplikasi.
 *
 * Script properties (Project Settings → Script properties):
 *   WEB_CLIENT_ID  ID klien OAuth bertipe "Web application" (sama dengan yang ditanam di aplikasi)
 *   PRIVATE_KEY    kunci rahasia RSA format PKCS#8 PEM (-----BEGIN PRIVATE KEY----- ...)
 *   LEASE_DAYS     (opsional) lama satu sewa lisensi, bawaan 30 hari
 *   MAX_DEVICES    (opsional) perangkat per pembeli bila kolom E kosong, bawaan 2
 *   SHEET_NAME     (opsional) nama lembar, bawaan "Lisensi"
 *
 * Kolom Sheet: A Email | B Tanggal bayar | C Paket | D Status (aktif/dicabut) | E Maks perangkat | F Perangkat (diisi
 * otomatis) | G Catatan | H Terakhir cek (otomatis) | I Riwayat lepas (otomatis)
 */

var VERSION = 'v1';

function prop_(name, fallback) {
  var v = PropertiesService.getScriptProperties().getProperty(name);
  return (v === null || v === '') ? fallback : v;
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

/** Jalankan sekali dari editor skrip: membuat lembar dan judul kolomnya. */
function siapkan() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var name = prop_('SHEET_NAME', 'Lisensi');
  var sh = ss.getSheetByName(name) || ss.insertSheet(name);
  sh.getRange(1, 1, 1, 9).setValues([['Email', 'Tanggal bayar', 'Paket', 'Status', 'Maks perangkat', 'Perangkat', 'Catatan', 'Terakhir cek', 'Riwayat lepas']]);
  sh.setFrozenRows(1);
}

function doGet() {
  return json_({ ok: false, status: 'ping', msg: 'Server lisensi WInote aktif.' });
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(20000);
    return json_(handle_(e && e.parameter ? e.parameter : {}));
  } catch (err) {
    return json_({ ok: false, status: 'galat', msg: 'Server sibuk atau galat, coba lagi sebentar lagi.' });
  } finally {
    try { lock.releaseLock(); } catch (x) {}
  }
}

/** Gmail tidak membedakan titik dan +tag di bagian depan; samakan supaya "a.b+x@gmail.com" = "ab@gmail.com". */
function normalizeEmail_(email) {
  var s = String(email || '').trim().toLowerCase();
  var at = s.lastIndexOf('@');
  if (at < 1) return s;
  var local = s.substring(0, at), domain = s.substring(at + 1);
  if (domain === 'gmail.com' || domain === 'googlemail.com') {
    local = local.split('+')[0].replace(/\./g, '');
    domain = 'gmail.com';
  }
  return local + '@' + domain;
}

/** Email terverifikasi dari ID token, atau null bila tidak sah. */
function verifyToken_(idToken) {
  if (!idToken) return null;
  var r = UrlFetchApp.fetch('https://oauth2.googleapis.com/tokeninfo?id_token=' + encodeURIComponent(idToken), { muteHttpExceptions: true });
  if (r.getResponseCode() !== 200) return null;
  var t = JSON.parse(r.getContentText());
  if (t.aud !== prop_('WEB_CLIENT_ID', '')) return null;
  if (t.iss !== 'accounts.google.com' && t.iss !== 'https://accounts.google.com') return null;
  if (String(t.email_verified) !== 'true') return null;
  if (Number(t.exp) * 1000 < Date.now()) return null;
  return t.email ? normalizeEmail_(t.email) : null;
}

function parseDevices_(cell) {
  var out = [];
  String(cell || '').split('\n').forEach(function (line) {
    var p = line.split(';');
    if (p[0].trim()) out.push({ id: p[0].trim(), name: (p[1] || '').trim(), at: (p[2] || '').trim() });
  });
  return out;
}

function formatDevices_(list) {
  return list.map(function (d) { return d.id + ';' + d.name.replace(/[;\n]/g, ' ') + ';' + d.at; }).join('\n');
}

/** Kunci sering tertempel jadi satu baris (baris baru jadi spasi): ambil isinya saja lalu susun ulang sebagai PEM. */
function normalizePem_(raw) {
  var body = String(raw || '').replace(/-----BEGIN [A-Z ]+-----/, '').replace(/-----END [A-Z ]+-----/, '').replace(/\s+/g, '');
  var lines = body.match(/.{1,64}/g) || [];
  return '-----BEGIN PRIVATE KEY-----\n' + lines.join('\n') + '\n-----END PRIVATE KEY-----\n';
}

function sign_(payload) {
  var sig = Utilities.computeRsaSha256Signature(payload, normalizePem_(prop_('PRIVATE_KEY', '')));
  return Utilities.base64Encode(sig);
}

/**
 * Pembeli keluar dari lisensi di satu perangkat: sewa bertanda tangan yang tersimpan di perangkat dipakai sebagai
 * bukti (tanda tangan RSA bersifat deterministik, jadi cukup dihitung ulang dan dibandingkan). Maks. 3 kali
 * lepas per 30 hari per pembeli supaya satu lisensi tidak dibagi bergiliran ke banyak orang.
 */
function release_(p) {
  var payload = String(p.payload || ''), sig = String(p.sig || '');
  var f = payload.split('|');
  if (f.length !== 6 || f[0] !== VERSION || !sig || sign_(payload) !== sig) {
    return { ok: false, status: 'token', msg: 'Lisensi di perangkat ini tidak sah.' };
  }
  var email = normalizeEmail_(f[1]), device = f[2];
  var sh = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(prop_('SHEET_NAME', 'Lisensi'));
  if (!sh || sh.getLastRow() < 2) return { ok: false, status: 'belum', msg: 'Email belum terdaftar.' };
  var rows = sh.getRange(2, 1, sh.getLastRow() - 1, 9).getValues();
  for (var i = 0; i < rows.length; i++) {
    if (normalizeEmail_(rows[i][0]) !== email) continue;
    var rowNo = i + 2;
    var devices = parseDevices_(rows[i][5]);
    var rest = devices.filter(function (d) { return d.id !== device; });
    if (rest.length === devices.length) return { ok: true, status: 'lepas', msg: 'Perangkat ini sudah tidak tercatat.' };
    var now = Date.now(), month = 30 * 24 * 3600 * 1000;
    var history = String(rows[i][8] || '').split(';').map(Number).filter(function (t) { return t > now - month; });
    if (history.length >= 3) {
      return { ok: false, status: 'batas', msg: 'Pelepasan perangkat sudah 3 kali dalam 30 hari. Hubungi penjual untuk melepas perangkat ini.' };
    }
    history.push(now);
    sh.getRange(rowNo, 6).setValue(formatDevices_(rest));
    sh.getRange(rowNo, 9).setValue(history.join(';'));
    return { ok: true, status: 'lepas', msg: 'Perangkat dilepas.' };
  }
  return { ok: false, status: 'belum', msg: 'Email belum terdaftar.' };
}

function handle_(p) {
  if (p.action === 'lepas') return release_(p);
  var email = verifyToken_(p.idToken);
  if (!email) return { ok: false, status: 'token', msg: 'Login Google tidak bisa diverifikasi. Coba masuk lagi.' };
  var device = String(p.device || '').replace(/[^A-Za-z0-9]/g, '').substring(0, 64);
  if (!device) return { ok: false, status: 'galat', msg: 'Kode perangkat tidak ada.' };
  var deviceName = String(p.name || 'Perangkat').substring(0, 60);

  var sh = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(prop_('SHEET_NAME', 'Lisensi'));
  if (!sh) return { ok: false, status: 'galat', msg: 'Lembar lisensi belum disiapkan.' };
  var last = sh.getLastRow();
  if (last < 2) return { ok: false, status: 'belum', msg: 'Email ' + email + ' belum terdaftar.', email: email };
  var rows = sh.getRange(2, 1, last - 1, 8).getValues();
  var idx = -1;
  for (var i = 0; i < rows.length; i++) {
    if (normalizeEmail_(rows[i][0]) === email) { idx = i; break; }
  }
  if (idx < 0) return { ok: false, status: 'belum', msg: 'Email ' + email + ' belum terdaftar.', email: email };

  var row = rows[idx], rowNo = idx + 2;
  var status = String(row[3] || '').trim().toLowerCase();
  if (status !== 'aktif') return { ok: false, status: 'dicabut', msg: 'Lisensi untuk ' + email + ' tidak aktif.', email: email };

  var max = Number(row[4]) > 0 ? Number(row[4]) : Number(prop_('MAX_DEVICES', '2'));
  var devices = parseDevices_(row[5]);
  var known = devices.some(function (d) { return d.id === device; });
  if (!known) {
    if (devices.length >= max) {
      return {
        ok: false, status: 'penuh', email: email,
        msg: 'Lisensi ini sudah dipakai di ' + devices.length + ' perangkat (' + devices.map(function (d) { return d.name; }).join(', ') + '). Hubungi penjual untuk mengganti perangkat.'
      };
    }
    devices.push({ id: device, name: deviceName, at: Utilities.formatDate(new Date(), 'Asia/Jakarta', 'yyyy-MM-dd') });
    sh.getRange(rowNo, 6).setValue(formatDevices_(devices));
  }
  sh.getRange(rowNo, 8).setValue(new Date());

  var now = Date.now();
  var days = Number(prop_('LEASE_DAYS', '30'));
  var plan = String(row[2] || 'lifetime').replace(/[|\n]/g, ' ');
  var payload = [VERSION, email, device, now, now + days * 24 * 3600 * 1000, plan].join('|');
  return { ok: true, payload: payload, sig: sign_(payload) };
}
