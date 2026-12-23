package com.jc.pdf.documents

import java.io.*
import java.util.Locale
import java.util.zip.ZipFile
import java.nio.ByteBuffer
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry

data class ArchiveMember(val path:String,val size:Long,val directory:Boolean,val ordinal:Int,val locked:Boolean=false)
data class ArchiveRow(val path:String,val directory:Boolean,val size:Long,val count:Int,val member:ArchiveMember?=null){
 val name get()=path.substringAfterLast('/')
}
class ArchiveIndex(raw:List<ArchiveMember>){
 companion object{
  const val MAX_ITEMS=50_000
  const val MAX_FILE=1_073_741_824L
  const val MAX_OUTPUT=4_294_967_296L
  fun safePath(raw:String):String?{
   var n=raw
   while(n.startsWith("./"))n=n.substring(2)
   n=n.trimEnd('/')
   return n.takeIf{it.length in 1..1024&&it.split('/').size<=64&&!it.startsWith("/")&&!it.contains('\\')&&!it.contains(':')&&!it.any{c->c.code<32||c.code==127}&&it.split('/').none{p->p.isEmpty()||p=="."||p==".."}}
  }
 }
 val members:List<ArchiveMember>
 val skipped:Int
 private val rows:Map<String,ArchiveRow>
 private val children:Map<String,List<ArchiveRow>>
 init{
  require(raw.size<=MAX_ITEMS){"Archive exceeds the 50,000-entry safety limit"}
  val unique=linkedMapOf<String,ArchiveMember>();val duplicates=hashSetOf<String>();var rejects=0
  raw.forEach{m->val n=safePath(m.path);if(n==null||n in duplicates)rejects++ else if(unique.containsKey(n)){unique.remove(n);duplicates.add(n);rejects+=2}else unique[n]=m.copy(path=n)}
  // Disallow file/directory path collisions. A directory may be implied by a child.
  val implied=hashSetOf<String>()
  unique.keys.forEach{k->var p=k.substringBeforeLast('/',"");while(p.isNotEmpty()){implied.add(p);require(implied.size<=100_000){"Archive has too many implied folders"};p=p.substringBeforeLast('/',"")}}
  val valid=unique.values.filter{m->if(!m.directory&&m.path in implied){rejects++;false}else true}
  members=valid;skipped=rejects
  val counts=hashMapOf<String,Int>()
  for(m in valid){var p=m.path.substringBeforeLast('/',"");while(p.isNotEmpty()){counts[p]=(counts[p]?:0)+if(m.directory)0 else 1;p=p.substringBeforeLast('/',"")}}
  val map=linkedMapOf<String,ArchiveRow>()
  implied.forEach{map[it]=ArchiveRow(it,true,0,counts[it]?:0)}
  for(m in valid)map[m.path]=ArchiveRow(m.path,m.directory,m.size,if(m.directory)counts[m.path]?:0 else 1,m)
  rows=map
  children=rows.values.groupBy{it.path.substringBeforeLast('/',"")}
 }
 fun list(folder:String,query:String="",sort:Int=0):List<ArchiveRow>{
  val visible=if(query.isBlank())children[folder].orEmpty()else rows.values.filter{(folder.isEmpty()||it.path.startsWith("$folder/"))&&it.path.contains(query,true)}
  val cmp=compareBy<ArchiveRow>{!it.directory}.thenComparator{a,b->when(sort){1->b.size.compareTo(a.size);2->b.name.compareTo(a.name,true);else->a.name.compareTo(b.name,true)}}.thenBy{it.path}
  return visible.sortedWith(cmp)
 }
 fun matching(row:ArchiveRow)=if(row.directory)members.filter{it.path==row.path||it.path.startsWith(row.path+"/")}else listOfNotNull(row.member)
 fun scope(visible:List<ArchiveRow>):Set<String>{
  val paths=visible.map{it.path}.toHashSet();val folders=visible.filter{it.directory}.map{it.path}.toHashSet()
  return members.filter{m->if(m.path in paths)true else {var p=m.path.substringBeforeLast('/',"");var yes=false;while(p.isNotEmpty()){if(p in folders){yes=true;break};p=p.substringBeforeLast('/',"")};yes}}.map{it.path}.toSet()
 }
 fun total(selected:Set<String>)=members.filter{!it.directory&&it.path in selected}.fold(0L){s,m->if(m.size<0)s else (s+m.size.coerceAtMost(MAX_OUTPUT+1)).coerceAtMost(MAX_OUTPUT+1)}
}
interface ArchiveSource{
 val index:ArchiveIndex
 fun stream(selected:Set<String>,cancel:()->Unit,write:(ArchiveMember, (OutputStream)->Unit)->Unit)
}
class ZipArchiveSource(private val file:File):ArchiveSource{
 override val index:ArchiveIndex=ZipFile(file).use{zip->
  require(zip.size()<=ArchiveIndex.MAX_ITEMS){"Archive exceeds the 50,000-entry safety limit"}
  ArchiveIndex(zip.entries().asSequence().mapIndexed{i,e->ArchiveMember(e.name,e.size,e.isDirectory,i)}.toList())
 }
 override fun stream(selected:Set<String>,cancel:()->Unit,write:(ArchiveMember,(OutputStream)->Unit)->Unit){
  val targets=index.members.filter{it.path in selected}.associateBy{it.ordinal}
  ZipFile(file).use{zip->val entries=zip.entries();var i=0;while(entries.hasMoreElements()){cancel();val e=entries.nextElement();val m=targets[i++]?:continue
   write(m){out->if(!m.directory)zip.getInputStream(e).use{input->val crc=java.util.zip.CRC32();var count=0L
    val checked=object:OutputStream(){override fun write(b:Int){out.write(b);crc.update(b);count++};override fun write(b:ByteArray,off:Int,len:Int){out.write(b,off,len);crc.update(b,off,len);count+=len}}
    copyBounded(input,checked,cancel);require((e.size<0||e.size==count)&&(e.crc<0||e.crc==crc.value)){"ZIP entry failed integrity check"}
   }}
  }}
 }
}
internal fun copyBounded(input:InputStream,out:OutputStream,cancel:()->Unit){
 val buf=ByteArray(65536);var count=0L
 while(true){cancel();val n=input.read(buf);if(n<0)break;if(n==0)continue;count+=n;require(count<=ArchiveIndex.MAX_FILE){"Individual file exceeds 1 GiB extraction limit"};out.write(buf,0,n)}
}
/** Native provider for RAR4/5, 7z, TAR and compressed streams. Explicit filter/format allowlist. */
class NativeArchiveSource(private val file:File,private val filename:String,private val cancel:()->Unit):ArchiveSource{
 private fun <T> useArchive(block:(Long)->T):T{
  val a=Archive.readNew()
  try{
   for(f in intArrayOf(Archive.FILTER_NONE,Archive.FILTER_GZIP,Archive.FILTER_BZIP2,Archive.FILTER_XZ,Archive.FILTER_LZMA,Archive.FILTER_LZ4,Archive.FILTER_ZSTD,Archive.FILTER_COMPRESS))Archive.readSupportFilterByCode(a,f)
   for(f in intArrayOf(Archive.FORMAT_TAR,Archive.FORMAT_ZIP,Archive.FORMAT_RAR,Archive.FORMAT_RAR_V5,Archive.FORMAT_7ZIP,Archive.FORMAT_CPIO,Archive.FORMAT_AR,Archive.FORMAT_CAB,Archive.FORMAT_ISO9660,Archive.FORMAT_LHA))Archive.readSupportFormatByCode(a,f)
   if(filename.substringAfterLast('.').lowercase(Locale.ROOT) in setOf("gz","bz2","xz","lzma","zst","lz4","z"))Archive.readSupportFormatRaw(a)
   Archive.readOpenFileName(a,file.absolutePath.toByteArray(Charsets.UTF_8),65536L)
   return block(a)
  }finally{Archive.readFree(a)}
 }
 private fun path(a:Long,e:Long):String{
  if(Archive.format(a)==Archive.FORMAT_RAW)return filename.substringBeforeLast('.',filename+".out")
  return ArchiveEntry.pathnameUtf8(e)?:ArchiveEntry.pathname(e)?.toString(Charsets.UTF_8)?:""
 }
 override val index:ArchiveIndex=useArchive{a->
  val raw=ArrayList<ArchiveMember>();var i=0
  while(true){cancel();val e=Archive.readNextHeader(a);if(e==0L)break;require(i<ArchiveIndex.MAX_ITEMS){"Archive exceeds the 50,000-entry safety limit"}
   val type=ArchiveEntry.filetype(e);val dir=type==ArchiveEntry.AE_IFDIR
   if((dir||type==ArchiveEntry.AE_IFREG)&&!ArchiveEntry.hardlinkIsSet(e)&&ArchiveEntry.symlink(e)==null)
    raw.add(ArchiveMember(path(a,e),if(ArchiveEntry.sizeIsSet(e))ArchiveEntry.size(e)else -1,dir,i,ArchiveEntry.isEncrypted(e)))
   else raw.add(ArchiveMember("",0,false,i))
   i++
  };ArchiveIndex(raw)
 }
 override fun stream(selected:Set<String>,cancel:()->Unit,write:(ArchiveMember,(OutputStream)->Unit)->Unit){
  val targets=index.members.filter{it.path in selected}.associateBy{it.ordinal}
  useArchive{a->var i=0;val buf=ByteBuffer.allocateDirect(65536);val bytes=ByteArray(65536)
   while(true){cancel();val e=Archive.readNextHeader(a);if(e==0L)break;val m=targets[i++]?:continue
    require(ArchiveIndex.safePath(path(a,e))==m.path){"Archive entry changed"}
    require(!m.locked){"Encrypted entry is not supported"}
    write(m){out->if(!m.directory){var count=0L;while(true){cancel();buf.clear();Archive.readData(a,buf);val n=buf.position();if(n==0)break;count+=n;require(count<=ArchiveIndex.MAX_FILE){"Individual file exceeds 1 GiB extraction limit"};buf.flip();buf.get(bytes,0,n);out.write(bytes,0,n)};require(m.size<0||count==m.size){"Archive entry size mismatch"}}}
   }
  }
 }
}
