from pathlib import Path
import zipfile,tarfile,io,struct,zlib,ctypes,gzip,bz2,lzma
p=Path('tooling/fixtures'); payload=b'JC Documents archive extraction test\nORBIT 12345\n'
def write_zip():
 with zipfile.ZipFile(p/'Large-2501-files.zip','w',zipfile.ZIP_DEFLATED) as z:
  for i in range(2501):z.writestr(f'project/src/f{i:04}.txt',f'Synthetic file {i}\nORBIT 12345')
  z.writestr('project/empty/','')
  z.writestr('README.txt',payload)
write_zip()
with tarfile.open(p/'Sample.tar.gz','w:gz') as t:
 for name,data in [('notes/readme.txt',payload),('notes/sample.json',b'{"stage":"archive test"}')]:
  info=tarfile.TarInfo(name);info.size=len(data);t.addfile(info,io.BytesIO(data))
for n,writer in [('Sample.txt.gz',gzip.compress),('Sample.txt.bz2',bz2.compress),('Sample.txt.xz',lzma.compress)]:(p/n).write_bytes(writer(payload))
# Store-only RAR4 with valid per-header checksums and nested files.
def header(t,flags,body):
 h=struct.pack('<BHH',t,flags,7+len(body))+body
 return struct.pack('<H',zlib.crc32(h)&65535)+h
rar=bytearray(b'Rar!\x1a\x07\x00')
rar+=header(0x73,0,bytes(6))
for name,data in [(b'notes/readme.txt',payload),(b'notes/sample.json',b'{"stage":"archive test"}')]:
 body=struct.pack('<IIBIIBBHI',len(data),len(data),3,zlib.crc32(data),0,20,0x30,len(name),0o100644)+name
 rar+=header(0x74,0x8000,body)+data
rar+=header(0x7b,0,bytes())
(p/'Sample.rar').write_bytes(rar)
# Generate a 7z with the system libarchive writer, independently of the app.
L=ctypes.CDLL('libarchive.so.13')
def fn(name,result,*types):
 f=getattr(L,name);f.restype=result;f.argtypes=types;return f
P=ctypes.c_void_p;I=ctypes.c_int;S=ctypes.c_char_p;LON=ctypes.c_longlong
new=fn('archive_write_new',P);set7=fn('archive_write_set_format_7zip',I,P);op=fn('archive_write_open_filename',I,P,S)
entry=fn('archive_entry_new',P);pathname=fn('archive_entry_set_pathname',None,P,S);sz=fn('archive_entry_set_size',None,P,LON);typ=fn('archive_entry_set_filetype',None,P,I);perm=fn('archive_entry_set_perm',None,P,I)
head=fn('archive_write_header',I,P,P);write=fn('archive_write_data',ctypes.c_ssize_t,P,S,ctypes.c_size_t);free_entry=fn('archive_entry_free',None,P);close=fn('archive_write_close',I,P);free=fn('archive_write_free',I,P)
a=new();assert a and set7(a)==0 and op(a,str(p/'Sample.7z').encode())==0
for n,b in [(b'notes/readme.txt',payload),(b'notes/sample.json',b'{"stage":"archive test"}')]:
 e=entry();pathname(e,n);sz(e,len(b));typ(e,0o100000);perm(e,0o644);assert head(a,e)==0;assert write(a,b,len(b))==len(b);free_entry(e)
assert close(a)==0 and free(a)==0
# Independent desktop libarchive verifies real format headers and recovered data.
readnew=fn('archive_read_new',P);filterall=fn('archive_read_support_filter_all',I,P);formatall=fn('archive_read_support_format_all',I,P);raw=fn('archive_read_support_format_raw',I,P)
openread=fn('archive_read_open_filename',I,P,S,ctypes.c_size_t);nex=fn('archive_read_next_header',I,P,ctypes.POINTER(P));read=fn('archive_read_data',ctypes.c_ssize_t,P,P,ctypes.c_size_t);rfree=fn('archive_read_free',I,P);name=fn('archive_entry_pathname',S,P);err=fn('archive_error_string',S,P)
for n in ['Sample.7z','Sample.rar','Sample.tar.gz','Sample.txt.gz','Sample.txt.bz2','Sample.txt.xz']:
 a=readnew();filterall(a);formatall(a);raw(a);assert openread(a,str(p/n).encode(),65536)==0
 paths=[];values=[];e=P()
 while True:
  code=nex(a,ctypes.byref(e))
  if code==1:break
  assert code==0,(n,code,err(a))
  paths.append(name(e).decode());b=ctypes.create_string_buffer(65536);data=bytearray()
  while True:
   count=read(a,b,len(b));assert count>=0,(n,err(a))
   if not count:break
   data+=b.raw[:count]
  values.append(bytes(data))
 assert payload in values,(n,paths,values);rfree(a);print(n,paths)
