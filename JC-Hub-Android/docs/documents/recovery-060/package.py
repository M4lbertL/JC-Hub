"""Repackage verified 0.5.0 resources + libraries, replacing JC DEX and adding libarchive."""
from pathlib import Path
import re,struct,zipfile
base=Path('inputs/JCDocuments-0.5.0-Plugin.apk')
out=Path('tooling/recovery/unsigned.apk')
MIMES=['application/vnd.rar','application/x-rar-compressed','application/x-7z-compressed','application/x-tar','application/gzip','application/x-bzip2','application/x-xz','application/zstd','application/x-cpio']
def manifest(b):
 chunks=[];p=8;ids=[];strings=[];done=0;inserted=False
 while p<len(b):
  t,h,s=struct.unpack_from('<HHI',b,p);c=bytearray(b[p:p+s]);p+=s
  assert s>=h>=8
  if t==1:
   cnt,styles,flags,starts,styleoff=struct.unpack_from('<IIIII',c,8);assert styles==0 and flags==0 and h==28
   for i in range(cnt):
    q=starts+struct.unpack_from('<I',c,h+4*i)[0];n=struct.unpack_from('<H',c,q)[0];strings.append(c[q+2:q+2+2*n].decode('utf-16le'))
   assert strings.count('0.5.0-plugin')==1;strings[strings.index('0.5.0-plugin')]='0.6.0-plugin'
   for m in MIMES:
    if m not in strings:strings.append(m)
   offsets=[];payload=bytearray()
   for word in strings:
    offsets.append(len(payload));encoded=word.encode('utf-16le');payload+=struct.pack('<H',len(encoded)//2)+encoded+b'\0\0'
   payload+=bytes((-len(payload))%4);start=28+4*len(strings)
   c=bytearray(struct.pack('<HHIIIIII',1,28,start+len(payload),len(strings),0,0,start,0)+struct.pack('<'+'I'*len(offsets),*offsets)+payload)
  if t==0x180:ids=list(struct.unpack_from('<'+'I'*((s-h)//4),c,h))
  if t==0x102:
   off,ln,num=struct.unpack_from('<HHH',c,24);zip_attr=None
   for i in range(num):
    pos=16+off+i*ln;name,raw=struct.unpack_from('<II',c,pos+4);rid=ids[name] if name<len(ids) else 0
    if rid==0x0101021b:
     assert struct.unpack_from('<I',c,pos+16)[0]==7;struct.pack_into('<I',c,pos+16,8);done+=1
    if rid==0x01010026 and raw<len(strings) and strings[raw]=='application/zip' and num==1:zip_attr=pos
   if zip_attr is not None:
    assert not inserted;inserted=True
    # Duplicate entire data element (including following end tag).
    next_type,next_h,next_s=struct.unpack_from('<HHI',b,p);assert next_type==0x103
    end=b[p:p+next_s];chunks.extend([bytes(c),end]);p+=next_s
    for m in MIMES:
     clone=bytearray(c);i=strings.index(m);struct.pack_into('<I',clone,zip_attr+8,i);struct.pack_into('<I',clone,zip_attr+16,i);chunks.extend([bytes(clone),end])
    continue
  chunks.append(bytes(c))
 assert done==1 and inserted
 body=b''.join(chunks);return struct.pack('<HHI',3,8,len(body)+8)+body
with zipfile.ZipFile(base) as src,zipfile.ZipFile(out,'w') as dst:
 for e in src.infolist():
  n=e.filename
  if n.startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.DSA','.EC')):continue
  data=src.read(n)
  if n=='AndroidManifest.xml':data=manifest(data)
  elif n=='classes3.dex':continue
  dst.writestr(e,data)
 for i,p in enumerate(sorted(Path('tooling/recovery/app-dex').glob('classes*.dex')),3):dst.write(p,f'classes{i}.dex',compress_type=zipfile.ZIP_DEFLATED)
 with zipfile.ZipFile('tooling/jars/libarchive.aar') as lib:
  for n in lib.namelist():
   if n.startswith('jni/') and n.endswith('.so'):dst.writestr(n.replace('jni/','lib/',1),lib.read(n),compress_type=zipfile.ZIP_STORED)
 for n in next(Path('work').iterdir()).joinpath('tools/pdf/src/main/assets/licenses').glob('libarchive-*'):
  dst.write(n,'assets/licenses/'+n.name,compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(out) as z:assert z.testzip() is None
