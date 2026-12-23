"""Repackage a verified baseline's unchanged resources/dependencies with recompiled JC application DEX."""
from pathlib import Path
import zipfile,struct,re
base=Path('inputs/JCDocuments-0.3.0-Plugin.apk')
out=Path('tooling/recovery/unsigned.apk')
def manifest(b):
 b=bytearray(b);p=8;stringpool=None;ids=[];done=0
 while p<len(b):
  typ,h,size=struct.unpack_from('<HHI',b,p)
  assert size>=h>=8
  if typ==1:
   stringpool=(p,h,size)
  if typ==0x180:ids=list(struct.unpack_from('<'+'I'*((size-h)//4),b,p+h))
  if typ==0x102:
   n=struct.unpack_from('<I',b,p+20)[0]
   off,ln,num=struct.unpack_from('<HHH',b,p+24)
   for i in range(num):
    pos=p+16+off+i*ln
    name,raw=struct.unpack_from('<II',b,pos+4)
    rid=ids[name] if name<len(ids) else 0
    if rid==0x0101021b:
     assert struct.unpack_from('<I',b,pos+16)[0]==4
     struct.pack_into('<I',b,pos+16,5);done+=1
    if rid==0x0101021c:
     # Existing version string is same byte length; update its referenced pool bytes.
     idx=struct.unpack_from('<I',b,pos+16)[0]
     sp,sh,ss=stringpool
     cnt,_,flags,starts,_=struct.unpack_from('<IIIII',b,sp+8)
     offset=struct.unpack_from('<I',b,sp+sh+4*idx)[0];q=sp+starts+offset
     if flags&0x100:
      def length(q):
       x=b[q];return (((x&127)<<8)|b[q+1],q+2) if x&128 else (x,q+1)
      _,q=length(q);n,q=length(q)
      old=b'0.3.0-plugin';new=b'0.3.1-plugin'
     else:
      n=struct.unpack_from('<H',b,q)[0]*2;q+=2
      old='0.3.0-plugin'.encode('utf-16le');new='0.3.1-plugin'.encode('utf-16le')
     assert bytes(b[q:q+n])==old,bytes(b[q:q+n]);b[q:q+n]=new;done+=1
  p+=size
 assert done==2,done
 return bytes(b)
with zipfile.ZipFile(base) as src,zipfile.ZipFile(out,'w') as dst:
 dex=sorted(n for n in src.namelist() if re.fullmatch(r'classes\d*\.dex',n))
 for e in src.infolist():
  n=e.filename
  if n.startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.DSA','.EC')):continue
  data=src.read(n)
  if n=='AndroidManifest.xml':data=manifest(data)
  elif n in dex:data=(Path('tooling/recovery/retained')/n).read_bytes()
  dst.writestr(e,data)
 for i,p in enumerate(sorted(Path('tooling/recovery/app-dex').glob('classes*.dex')),len(dex)+1):
  dst.write(p,f'classes{i}.dex',compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(out) as z:assert z.testzip() is None
