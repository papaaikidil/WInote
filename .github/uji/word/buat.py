#!/usr/bin/env python3
"""Berkas Word uji untuk pembaca WInote: contoh.docx (python-docx), lalu contoh.doc dan contoh-lo.docx (LibreOffice)."""
import os, subprocess, sys
from docx import Document
from docx.enum.section import WD_ORIENT
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image, ImageDraw

out = sys.argv[1] if len(sys.argv) > 1 else "fixtures"
os.makedirs(out, exist_ok=True)

img = Image.new("RGB", (400, 200), (40, 110, 200))
d = ImageDraw.Draw(img)
d.ellipse((140, 40, 260, 160), fill=(250, 200, 40))
img.save(os.path.join(out, "logo.png"))

doc = Document()
sec = doc.sections[0]
sec.page_width, sec.page_height = Cm(21), Cm(29.7)
sec.left_margin = sec.right_margin = Cm(2.5)
sec.top_margin = sec.bottom_margin = Cm(2)

doc.add_heading("Laporan Penyulingan", level=1)
p = doc.add_paragraph("Paragraf biasa dengan ")
p.add_run("tebal").bold = True
p.add_run(", ")
p.add_run("miring").italic = True
p.add_run(", ")
p.add_run("garis bawah").underline = True
r = p.add_run(", coret")
r.font.strike = True
p.add_run(", dan ")
r = p.add_run("merah besar")
r.font.color.rgb = RGBColor(0xC0, 0x10, 0x10)
r.font.size = Pt(16)
p.add_run(".")

p = doc.add_paragraph("Rata tengah")
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
p = doc.add_paragraph("Rata kanan")
p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
p = doc.add_paragraph("Paragraf rata kanan-kiri yang cukup panjang supaya terlipat menjadi beberapa baris di halaman, " * 3)
p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
p.paragraph_format.first_line_indent = Cm(1.27)
doc.add_paragraph("Nama\t: Wildan")

doc.add_paragraph("Butir pertama", style="List Bullet")
doc.add_paragraph("Butir kedua", style="List Bullet")
doc.add_paragraph("Langkah satu", style="List Number")
doc.add_paragraph("Langkah dua", style="List Number")
doc.add_paragraph("Langkah tiga", style="List Number")

t = doc.add_table(rows=4, cols=3)
t.style = "Table Grid"
t.alignment = WD_TABLE_ALIGNMENT.LEFT
hdr = ["Bahan", "Berat (kg)", "Keterangan"]
for i, h in enumerate(hdr):
    c = t.cell(0, i)
    c.text = h
    c.paragraphs[0].runs[0].bold = True
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), "D9EAD3")
    c._tc.get_or_add_tcPr().append(shd)
t.cell(1, 0).text = "Daun jeruk"
t.cell(1, 1).text = "120"
t.cell(1, 2).text = "Panen pagi"
t.cell(2, 0).text = "Kulit jeruk"
t.cell(2, 1).text = "40"
m = t.cell(1, 2).merge(t.cell(2, 2))   # gabung ke bawah
m.text = "Panen pagi\nDisuling sore"
t.cell(3, 0).merge(t.cell(3, 1)).text = "Jumlah"   # gabung ke samping
t.cell(3, 2).text = "160 kg"

doc.add_paragraph("Gambar logo:")
doc.add_picture(os.path.join(out, "logo.png"), width=Cm(6))
doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER

p = doc.add_paragraph("Sebelum pemisah halaman.")
p.add_run().add_break(WD_BREAK.PAGE)
p.add_run("Sesudah pemisah halaman.")
doc.add_heading("Bagian Dua", level=2)
for i in range(60):
    doc.add_paragraph(f"Baris isi nomor {i + 1} untuk menguji pindah halaman otomatis.")

path = os.path.join(out, "contoh.docx")
doc.save(path)
print("dibuat", path)

# LibreOffice: Word 97 (.doc) dan .docx tulisan LibreOffice.
for fmt, name in (("doc:MS Word 97", "contoh.doc"), ("docx:MS Word 2007 XML", "contoh-lo.docx")):
    tmp = os.path.join(out, "lo")
    os.makedirs(tmp, exist_ok=True)
    subprocess.run(["soffice", "--headless", "--convert-to", fmt, "--outdir", tmp, path], check=True,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=180)
    src = os.path.join(tmp, "contoh." + name.rsplit(".", 1)[1])
    os.replace(src, os.path.join(out, name))
    print("dibuat", name)
