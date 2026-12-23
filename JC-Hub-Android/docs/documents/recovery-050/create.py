from pathlib import Path
import zipfile, shutil, json
from PIL import Image, ImageDraw, ImageFont
from reportlab.pdfgen import canvas
from reportlab.lib.colors import HexColor
from reportlab.lib.utils import ImageReader
from reportlab.lib.pdfencrypt import StandardEncryption
root=Path('tooling/fixtures/files'); root.mkdir(exist_ok=True)
def w(n,s): (root/n).write_text(s,encoding='utf8')
w('Sample.txt','JC Documents test file\nSearch for ORBIT. Edit this sentence and save a copy.\nUnicode: café, 한국어, 日本語\n')
w('Sample.md','# JC Documents\n\n**Bold** and `inline code`.\n\n- [ ] Test editor\n- [x] Test preview\n\n```python\nprint("Example only")\n```\n')
w('sample.py','# Synthetic source, do not execute in JC Documents\ndef total(items):\n    return sum(items)\n\nprint(total([2, 3, 5]))\n')
w('sample.json','{"project":"JC Documents","samples":[{"id":1,"ok":true},{"id":2,"ok":false}]}\n')
w('sample.xml','<?xml version="1.0" encoding="UTF-8"?>\n<project><name>JC Documents</name><stage>7</stage></project>\n')
w('sample.yaml','project: JC Documents\nstage: 7\nfeatures:\n  - reader\n  - editor\n')
w('sample.toml','[reader]\nfont_size = 18\nwrap = true\n')
w('sample.ini','[display]\ncolor=cyan\nmode=dark\n')
w('sample.html','<!doctype html><html><head><title>Safe source</title></head><body><h1>JC Documents</h1><p>Source preview only.</p></body></html>')
w('sample.svg','<svg xmlns="http://www.w3.org/2000/svg" width="120" height="60"><rect x="1" y="1" width="118" height="58" fill="#65d9e9"/></svg>')
w('sample.csv','Item,Quantity,Unit price\nSample A,2,10.00\nSample B,3,5.00\n')
(root/'sample.bin').write_bytes(bytes(range(256))*24)
for i in (1,2):
 im=Image.new('RGB',(1200,800),'#e8f0f4');d=ImageDraw.Draw(im);d.rectangle((0,0,1200,125),fill='#20313f');f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',42);sm=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',32);d.text((45,35),f'JC DOCUMENTS / SAMPLE {i}',font=f,fill='#65d9e9');d.text((45,190),'Synthetic image for OCR and cropping.',font=sm,fill='#101b24');d.text((45,270),'ORBIT 12345',font=f,fill='#101b24');d.rectangle((45,390,1155,700),outline='#20313f',width=5);d.ellipse((470,420,730,680),fill='#65d9e9');im.save(root/f'Page-{i:02}.png')
with zipfile.ZipFile(root/'Sample-comic.cbz','w',zipfile.ZIP_DEFLATED) as z:
 for n in ['Page-02.png','Page-01.png']:z.write(root/n,n)
with zipfile.ZipFile(root/'Sample-book.epub','w') as z:
 z.writestr('mimetype','application/epub+zip',compress_type=zipfile.ZIP_STORED)
 z.writestr('META-INF/container.xml','''<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="EPUB/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>''')
 z.writestr('EPUB/content.opf','''<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">urn:uuid:af5d27cf-bf87-4a72-8aa4-51e55f3d82e1</dc:identifier><dc:title>Orbit Notes</dc:title><dc:language>en</dc:language><meta property="dcterms:modified">2026-12-23T00:00:00Z</meta></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="a" href="a.xhtml" media-type="application/xhtml+xml"/><item id="b" href="b.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="a"/><itemref idref="b"/></spine></package>''')
 z.writestr('EPUB/nav.xhtml','<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>Contents</title></head><body><nav epub:type="toc"><ol><li><a href="a.xhtml">Arrival</a></li><li><a href="b.xhtml">Return</a></li></ol></nav></body></html>')
 for n,title,body in [('a','Arrival','The station lights blinked cyan. Search for ORBIT.'),('b','Return','The crew returned safely. This is the end of the synthetic sample.')]:
  z.writestr(f'EPUB/{n}.xhtml',f'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>{title}</title></head><body><h1>{title}</h1><p>{body}</p></body></html>')
with zipfile.ZipFile(root/'Sample-archive.zip','w',zipfile.ZIP_DEFLATED) as z:
 for n in ['Sample.txt','sample.json','Page-01.png']:z.write(root/n,n)
def pdf(path,encrypted=False):
 c=canvas.Canvas(str(path),pagesize=(612,792),encrypt=StandardEncryption('test123',ownerPassword='owner-test123',strength=128) if encrypted else None)
 def head(title,number):
  c.setFillColor(HexColor('#20313f'));c.rect(0,700,612,92,fill=1,stroke=0);c.setFillColor(HexColor('#65d9e9'));c.setFont('Helvetica-Bold',22);c.drawString(42,742,title);c.setFillColor(HexColor('#101b24'));c.setFont('Helvetica',11);c.drawString(42,34,f'JC Documents synthetic fixture | Page {number}')
 head('Document editing test',1);c.setFont('Helvetica',14)
 for y,t in [(650,'Find text: ORBIT 12345'),(610,'Redaction target: SYNTHETIC-SECRET-42'),(570,'Highlight, underline, draw and add text here.'),(530,'Use Save copy to preserve the original.')]:c.drawString(42,y,t)
 c.rect(42,310,528,175);c.showPage()
 if not encrypted:
  head('Form and signature test',2);c.setFont('Helvetica',14);c.drawString(42,655,'Sample name:');c.acroForm.textfield(name='sample_name',x=160,y=640,width=280,height=28,value='Test User',borderWidth=1);c.drawString(42,570,'Signature area (drawing only):');c.rect(42,410,528,130);c.showPage()
  head('Image-only content for OCR',3);c.drawImage(str(root/'Page-01.png'),42,300,528,352);c.showPage()
 c.save()
pdf(root/'Sample-PDF.pdf');pdf(root/'Sample-protected.pdf',True)
src=next(Path('work').iterdir())/'tools/pdf/src/main/assets/templates'
for ext in ['docx','xlsx','pptx']:shutil.copyfile(src/f'new.{ext}',root/f'Office-template.{ext}')
