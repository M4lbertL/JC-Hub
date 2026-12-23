package com.jc.pdf.documents
object TableCodec {
 fun parse(s:String,sep:Char=','):MutableList<MutableList<String>>{
  require(sep==','||sep=='\t')
  val rows=mutableListOf<MutableList<String>>();var row=mutableListOf<String>();val b=StringBuilder()
  var quoted=false;var closed=false;var i=0
  fun cell(){require(row.size<256){"Maximum 256 columns"};row.add(b.toString());b.setLength(0);closed=false}
  fun line(){cell();require(rows.size<10000){"Maximum 10,000 rows"};rows.add(row);row=mutableListOf()}
  while(i<s.length){val c=s[i++]
   if(quoted){if(c=='"'){if(i<s.length&&s[i]=='"'){b.append('"');i++}else{quoted=false;closed=true}}else b.append(c)}
   else when(c){'"'->{require(!closed&&b.isEmpty()){"Malformed quoted cell"};quoted=true};sep->cell();'\r','\n'->{if(c=='\r'&&i<s.length&&s[i]=='\n')i++;line()};else->{require(!closed){"Unexpected text after quote"};b.append(c)}}
  }
  require(!quoted){"Unclosed quoted cell"};if(row.isNotEmpty()||b.isNotEmpty()||closed||s.isEmpty()||s.last()==sep)line()
  return rows
 }
 fun encode(rows:List<List<String>>,sep:Char=',',newline:String="\r\n")=rows.joinToString(newline){row->row.joinToString(sep.toString()){s->if(s.any{it==sep||it=='"'||it=='\r'||it=='\n'})"\""+s.replace("\"","\"\"")+"\"" else s}}
}
