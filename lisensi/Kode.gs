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

function doGet(e) {
  if (e && e.parameter && e.parameter.admin !== undefined) return adminPage_();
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


// ===================== Halaman admin (untuk penjual) =====================
// Dipasang sebagai deployment KEDUA: Terapkan > Deployment baru > Aplikasi web,
// "Jalankan sebagai: Pengguna yang mengakses aplikasi web", "Siapa yang punya akses: Siapa saja dengan akun Google".
// Alamatnya diakhiri /exec?admin . Hanya pemilik Spreadsheet yang boleh memakainya.

function adminOk_() {
  var me = String(Session.getActiveUser().getEmail() || '').toLowerCase();
  var owner = String(SpreadsheetApp.getActiveSpreadsheet().getOwner().getEmail() || '').toLowerCase();
  return me !== '' && me === owner;
}

function adminSheet_() {
  return SpreadsheetApp.getActiveSpreadsheet().getSheetByName(prop_('SHEET_NAME', 'Lisensi'));
}

/** Dipanggil dari halaman: daftar pembeli. */
function adminList() {
  if (!adminOk_()) throw new Error('Bukan pemilik.');
  var sh = adminSheet_(), n = sh.getLastRow();
  if (n < 2) return [];
  var v = sh.getRange(2, 1, n - 1, 8).getValues(), out = [];
  for (var i = 0; i < v.length; i++) {
    if (!v[i][0]) continue;
    out.push({
      email: String(v[i][0]), bayar: String(v[i][1] instanceof Date ? Utilities.formatDate(v[i][1], 'Asia/Jakarta', 'yyyy-MM-dd') : v[i][1]),
      paket: String(v[i][2]), status: String(v[i][3]), maks: String(v[i][4]),
      perangkat: parseDevices_(String(v[i][5])).length, catatan: String(v[i][6])
    });
  }
  return out;
}

/** Tambah atau ubah satu pembeli (dicari lewat email yang dinormalkan). */
function adminSave(d) {
  if (!adminOk_()) throw new Error('Bukan pemilik.');
  var email = String(d.email || '').trim().toLowerCase();
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) throw new Error('Email tidak valid.');
  var status = d.status === 'dicabut' ? 'dicabut' : 'aktif';
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    var sh = adminSheet_(), n = sh.getLastRow(), key = normalizeEmail_(email), row = 0;
    if (n >= 2) {
      var em = sh.getRange(2, 1, n - 1, 1).getValues();
      for (var i = 0; i < em.length; i++) if (normalizeEmail_(em[i][0]) === key) { row = i + 2; break; }
    }
    var baru = row === 0;
    if (baru) row = Math.max(n, 1) + 1;
    var bayar = String(d.bayar || '') || Utilities.formatDate(new Date(), 'Asia/Jakarta', 'yyyy-MM-dd');
    var maks = String(d.maks || '').replace(/[^0-9]/g, '');
    if (baru) sh.getRange(row, 1, 1, 4).setValues([[email, bayar, String(d.paket || 'lifetime'), status]]);
    else {
      sh.getRange(row, 3, 1, 2).setValues([[String(d.paket || 'lifetime'), status]]);
      if (d.bayar) sh.getRange(row, 2).setValue(bayar);
    }
    sh.getRange(row, 5).setValue(maks);
    sh.getRange(row, 7).setValue(String(d.catatan || ''));
    return baru ? 'Ditambahkan: ' + email : 'Diperbarui: ' + email;
  } finally { lock.releaseLock(); }
}

/** Kosongkan daftar perangkat pembeli (mis. ganti tablet). */
function adminReset(email) {
  if (!adminOk_()) throw new Error('Bukan pemilik.');
  var key = normalizeEmail_(email), sh = adminSheet_(), n = sh.getLastRow();
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    var em = n >= 2 ? sh.getRange(2, 1, n - 1, 1).getValues() : [];
    for (var i = 0; i < em.length; i++) if (normalizeEmail_(em[i][0]) === key) { sh.getRange(i + 2, 6).setValue(''); return 'Perangkat dikosongkan: ' + em[i][0]; }
    throw new Error('Email tidak ditemukan.');
  } finally { lock.releaseLock(); }
}

function adminPage_() {
  if (!adminOk_()) return HtmlService.createHtmlOutput('<p style="font-family:sans-serif;padding:24px">Halaman ini hanya untuk penjual WInote.</p>');
  return HtmlService.createHtmlOutput(ADMIN_HTML_).setTitle('Admin WInote').addMetaTag('viewport', 'width=device-width, initial-scale=1');
}

var ADMIN_HTML_ = '<!doctype html><meta charset="utf-8"><style>' +
  'body{font-family:system-ui,sans-serif;margin:0;padding:16px;background:#f6f1f7;color:#222}h1{font-size:20px;margin:0 0 12px}' +
  'input,select,button{font-size:16px;padding:10px;margin:4px 0;width:100%;box-sizing:border-box;border:1px solid #bbb;border-radius:8px;background:#fff}' +
  'button{background:#6b2d5c;color:#fff;border:0}button.k{background:#ddd;color:#222}.c{background:#fff;border-radius:12px;padding:12px;margin:8px 0}' +
  '.b{font-size:13px;color:#555}#m{padding:8px;color:#0a6b2d;font-weight:600}.x{color:#b00020}</style>' +
  '<h1>Pembeli WInote</h1><div class="c"><input id="e" type="email" placeholder="Email Google pembeli">' +
  '<select id="p"><option>lifetime</option><option>tahunan</option></select>' +
  '<select id="s"><option value="aktif">aktif</option><option value="dicabut">dicabut</option></select>' +
  '<input id="mk" type="number" placeholder="Maks perangkat (kosong = 2)"><input id="ct" placeholder="Catatan (mis. nama, WA)">' +
  '<button onclick="simpan()">Simpan</button></div><div id="m"></div>' +
  '<input id="q" placeholder="Cari email/catatan" oninput="gambar()"><div id="l"></div>' +
  '<script>var D=[];function pesan(t,x){var m=document.getElementById("m");m.textContent=t;m.className=x?"x":""}' +
  'function muat(){google.script.run.withSuccessHandler(function(r){D=r;gambar()}).withFailureHandler(function(e){pesan(e.message,1)}).adminList()}' +
  'function simpan(){var d={email:e.value,paket:p.value,status:s.value,maks:mk.value,catatan:ct.value};' +
  'google.script.run.withSuccessHandler(function(t){pesan(t);e.value="";ct.value="";mk.value="";muat()}).withFailureHandler(function(x){pesan(x.message,1)}).adminSave(d)}' +
  'function pilih(i){var r=D[i];e.value=r.email;p.value=r.paket;s.value=r.status;mk.value=r.maks;ct.value=r.catatan;scrollTo(0,0)}' +
  'function lepas(i){if(confirm("Kosongkan perangkat "+D[i].email+"?"))google.script.run.withSuccessHandler(function(t){pesan(t);muat()}).withFailureHandler(function(x){pesan(x.message,1)}).adminReset(D[i].email)}' +
  'function gambar(){var q=document.getElementById("q").value.toLowerCase(),h="";D.forEach(function(r,i){if((r.email+r.catatan).toLowerCase().indexOf(q)<0)return;' +
  'h+="<div class=c><b>"+esc(r.email)+"</b><div class=b>"+esc(r.paket)+" · "+esc(r.status)+" · "+r.perangkat+" perangkat · bayar "+esc(r.bayar)+"<br>"+esc(r.catatan)+"</div>' +
  '<button class=k onclick=pilih("+i+")>Ubah</button><button class=k onclick=lepas("+i+")>Kosongkan perangkat</button></div>"});l.innerHTML=h||"<p class=b>Belum ada.</p>"}' +
  'function esc(s){return String(s).replace(/[&<>"]/g,function(c){return{"&":"&amp;","<":"&lt;",">":"&gt;","\\"":"&quot;"}[c]})}muat()</script>';
