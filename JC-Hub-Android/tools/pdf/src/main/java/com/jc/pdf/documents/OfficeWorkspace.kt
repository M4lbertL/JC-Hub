package com.jc.pdf.documents
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.*
import android.view.*
import android.widget.*
class OfficeWorkspace(private val a:DocumentActivity){
 private val paper=0xfff6f7f9.toInt();private val ink=0xff17242c.toInt()
 private fun cell(text:String,width:Int,header:Boolean=false,click:(()->Unit)?=null)=TextView(a).apply{this.text=text;setTextColor(if(header)0xffa5d9e2.toInt()else ink);textSize=13f;gravity=Gravity.CENTER_VERTICAL;setPadding(a.dp(8),a.dp(5),a.dp(8),a.dp(5));maxLines=3;ellipsize=android.text.TextUtils.TruncateAt.END;background=android.graphics.drawable.GradientDrawable().apply{setColor(if(header)0xff21404a.toInt()else paper);setStroke(a.dp(1),0xffa6bbc2.toInt())};layoutParams=LinearLayout.LayoutParams(a.dp(width),a.dp(48));if(click!=null)setOnClickListener{a.safe(click)}}
 fun csv(bytes:ByteArray){
  val decoded=DocumentEngine.decode(bytes);val sep=if(a.currentName().endsWith(".tsv",true))'\t' else ',';val rows=TableCodec.parse(decoded.text,sep);var current=0;var col=1
  fun render(){
   a.showOtherPage(a.currentName());val root=a.content();val columns=rows.maxOfOrNull{it.size}?:1
   a.row(root,"‹ Rows" to {current=(current-25).coerceAtLeast(0);render()},"Add row" to {require(rows.size<10000);rows.add(MutableList(columns){""});current=((rows.size-1)/25)*25;a.markDirty();render()},"Rows ›" to {current=(current+25).coerceAtMost(((rows.size-1).coerceAtLeast(0)/25)*25);render()})
   a.row(root,"‹ Columns" to {col=(col-8).coerceAtLeast(1);render()},"Add column" to {require(columns<256);rows.forEach{while(it.size<columns+1)it.add("")};col=((columns)/8)*8+1;a.markDirty();render()},"Columns ›" to {col=(col+8).coerceAtMost(((columns-1)/8)*8+1);render()})
   val table=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};root.addView(ScrollView(a).apply{addView(HorizontalScrollView(a).apply{addView(table)})},LinearLayout.LayoutParams(-1,0,1f))
   val top=LinearLayout(a);top.addView(cell("#",48,true));for(j in col..minOf(columns,col+7))top.addView(cell(OfficeLayout.column(j),116,true));table.addView(top)
   for(i in current until minOf(rows.size,current+25)){val r=LinearLayout(a);r.addView(cell((i+1).toString(),48,true));for(j in col..minOf(columns,col+7)){val value=rows[i].getOrElse(j-1){""};r.addView(cell(value,116){a.ask(OfficeLayout.address(i+1,j),value,true){v->while(rows[i].size<j)rows[i].add("");rows[i][j-1]=v;a.markDirty();render()}})};table.addView(r)}
   a.row(root,"Save copy" to {val line=if(decoded.text.contains("\r\n"))"\r\n" else "\n";a.saveBytes(decoded.encode(TableCodec.encode(rows,sep,line)),a.currentName(),if(sep=='\t')"text/tab-separated-values"else"text/csv")})
  };render()
 }
 private fun text(fields:List<OfficeDocument.Field>,styles:List<OfficeLayout.Style>,scale:Float=1f):SpannableStringBuilder{
  val s=SpannableStringBuilder();fields.forEachIndexed{i,f->val start=s.length;s.append(f.value);val st=styles.getOrElse(i){OfficeLayout.Style()};if(s.length>start){if(st.bold||st.italic)s.setSpan(StyleSpan((if(st.bold)Typeface.BOLD else 0) or (if(st.italic)Typeface.ITALIC else 0)),start,s.length,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);if(st.underline)s.setSpan(UnderlineSpan(),start,s.length,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);s.setSpan(AbsoluteSizeSpan((st.points*scale).toInt().coerceIn(8,55),true),start,s.length,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);st.rgb?.let{runCatching{Color.parseColor("#$it")}.getOrNull()?.let{c->s.setSpan(ForegroundColorSpan(c),start,s.length,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)}}}};return s
 }
 fun office(kind:DocKind,bytes:ByteArray){
  val d=OfficeDocument(bytes,kind);var part=0;var row=1;var col=1;var wordPage=0;var structured=false
  val mime=when(kind){DocKind.WORD->"application/vnd.openxmlformats-officedocument.wordprocessingml.document";DocKind.SHEET->"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";else->"application/vnd.openxmlformats-officedocument.presentationml.presentation"}
  lateinit var render:()->Unit
  fun edit(f:OfficeDocument.Field){if(!f.editable){a.notice("Read-only formula or special value. Existing formula is preserved.");return};a.ask(f.label,f.value,true){d.edit(f,it);a.markDirty();render()}}
  fun format(f:OfficeDocument.Field,st:OfficeLayout.Style){
   val panel=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(a.dp(16),a.dp(8),a.dp(16),a.dp(8))}
   val bold=CheckBox(a).apply{text="Bold";isChecked=st.bold};val italic=CheckBox(a).apply{text="Italic";isChecked=st.italic};val under=CheckBox(a).apply{text="Underline";isChecked=st.underline};val size=EditText(a).apply{hint="Font size (6–96)";inputType=2;setText(st.points.toString())};val color=EditText(a).apply{hint="RGB hex, e.g. 234567";setText(st.rgb.orEmpty());setSingleLine(true)}
   listOf(bold,italic,under,size,color).forEach{panel.addView(it)}
   val dlg=AlertDialog.Builder(a).setTitle("Text formatting").setView(panel).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create();dlg.show();dlg.getButton(-1).setOnClickListener{a.safe{val n=size.text.toString().toInt();require(n in 6..96);val rgb=color.text.toString().removePrefix("#").takeIf{it.isNotBlank()};require(rgb==null||rgb.matches(Regex("[a-fA-F0-9]{6}")));d.format(f,OfficeLayout.Style(bold.isChecked,italic.isChecked,under.isChecked,n,rgb));a.markDirty();dlg.dismiss();render()}}
  }
  fun chooseRun(fields:List<OfficeDocument.Field>,styles:List<OfficeLayout.Style>){
   if(fields.isEmpty())return
   fun options(i:Int){val f=fields[i];AlertDialog.Builder(a).setTitle(f.value.take(70).ifBlank{"Text"}).setItems(arrayOf("Edit text","Format text")){_,j->a.safe{if(j==0)edit(f)else format(f,styles.getOrElse(i){OfficeLayout.Style()})}}.show()}
   if(fields.size==1)options(0)else AlertDialog.Builder(a).setTitle("Select text run").setItems(fields.map{it.value.take(80).ifBlank{"(empty)"}}.toTypedArray()){_,i->options(i)}.show()
  }
  render={
   a.showOtherPage(a.currentName());val root=a.content();val key=d.parts[part];val all=d.fields(key)
   if(kind!=DocKind.WORD)a.row(root,"‹ Part" to {part=(part-1).coerceAtLeast(0);row=1;col=1;render()},"${part+1} / ${d.parts.size}" to {AlertDialog.Builder(a).setTitle(if(kind==DocKind.SHEET)"Worksheets"else"Slides").setItems(d.parts.map{it.substringAfterLast('/')}.toTypedArray()){_,i->part=i;row=1;col=1;render()}.show()},"Part ›" to {part=(part+1).coerceAtMost(d.parts.lastIndex);row=1;col=1;render()})
   a.row(root,(if(structured)"Visual view"else"Text fields") to {structured=!structured;render()},"Save copy" to {a.saveBytes(d.save(),a.currentName(),mime)})
   if(structured){val list=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};root.addView(ScrollView(a).apply{addView(list)},LinearLayout.LayoutParams(-1,0,1f));all.take(500).forEach{f->list.addView(a.action(f.label+" · "+f.value.take(120)){edit(f)})}}
   else when(kind){
    DocKind.WORD->{
     val paragraphs=d.paragraphs(key);val last=((paragraphs.size-1).coerceAtLeast(0)/50);wordPage=wordPage.coerceIn(0,last)
     a.row(root,"‹ Section" to {wordPage=(wordPage-1).coerceAtLeast(0);render()},"${wordPage+1} / ${last+1}" to {a.notice("Approximate text layout; tables and complex page formatting are not faithfully rendered.")},"Section ›" to {wordPage=(wordPage+1).coerceAtMost(last);render()})
     val paperView=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL;setPadding(a.dp(18),a.dp(24),a.dp(18),a.dp(24));setBackgroundColor(paper)}
     root.addView(ScrollView(a).apply{addView(paperView)},LinearLayout.LayoutParams(-1,0,1f))
     paragraphs.drop(wordPage*50).take(50).forEach{p->paperView.addView(TextView(a).apply{this.text=text(p.fields,p.styles,1.15f);textSize=14f;setTextColor(ink);gravity=when(p.align){"center"->Gravity.CENTER_HORIZONTAL;"right"->Gravity.RIGHT;else->Gravity.LEFT};setPadding(a.dp(if(p.table)12 else 0),a.dp(3),0,a.dp(5));minHeight=a.dp(24);if(p.table)setBackgroundColor(0xffe8eef1.toInt());setOnClickListener{chooseRun(p.fields,p.styles)}})}
    }
    DocKind.SHEET->{
     val cells=all.mapNotNull{f->OfficeLayout.address(f.label)?.let{it to f}}.toMap()
     a.row(root,"‹ Rows" to {row=(row-25).coerceAtLeast(1);render()},"Go to cell" to {a.ask("Cell address",OfficeLayout.address(row,col)){val c=OfficeLayout.address(it)?:error("Invalid address");row=c.row;col=c.column;render()}},"Rows ›" to {row=(row+25).coerceAtMost(1048576);render()})
     a.row(root,"‹ Columns" to {col=(col-8).coerceAtLeast(1);render()},"Edit cell" to {a.ask("Cell address",OfficeLayout.address(row,col)){val c=OfficeLayout.address(it)?:error("Invalid address");val f=cells[c];if(f!=null)edit(f)else a.ask(it,"",true){v->d.setCell(key,it,v);a.markDirty();render()}}},"Columns ›" to {col=(col+8).coerceAtMost(16384);render()})
     val table=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};root.addView(ScrollView(a).apply{addView(HorizontalScrollView(a).apply{addView(table)})},LinearLayout.LayoutParams(-1,0,1f))
     val head=LinearLayout(a);head.addView(cell("#",62,true));for(c in col..minOf(col+7,16384))head.addView(cell(OfficeLayout.column(c),116,true));table.addView(head)
     for(r in row..minOf(row+24,1048576)){val line=LinearLayout(a);line.addView(cell(r.toString(),62,true));for(c in col..minOf(col+7,16384)){val f=cells[OfficeLayout.Cell(r,c)];val addr=OfficeLayout.address(r,c);line.addView(cell(f?.let{(if(!it.editable)"ƒ "else"")+d.displayValue(it)}.orEmpty(),116){if(f!=null)edit(f)else a.ask(addr,"",true){d.setCell(key,addr,it);a.markDirty();render()}})};table.addView(line)}
    }
    DocKind.SLIDES->{
     val boxes=d.slides(key);val preview=FrameLayout(a).apply{setBackgroundColor(paper)};val width=(a.resources.displayMetrics.widthPixels-a.dp(24)).coerceAtLeast(a.dp(220));val height=(width*0.5625f).toInt()
     root.addView(preview,LinearLayout.LayoutParams(-1,height))
     boxes.forEach{b->val view=TextView(a).apply{this.text=text(b.fields,b.styles,.7f);setTextColor(ink);textSize=12f;setPadding(a.dp(3),a.dp(2),a.dp(3),a.dp(2));b.fill?.let{runCatching{setBackgroundColor(Color.parseColor("#$it"))}};setOnClickListener{chooseRun(b.fields,b.styles)}};val lp=FrameLayout.LayoutParams((width*b.width).toInt().coerceAtLeast(1),(height*b.height).toInt().coerceAtLeast(1));lp.leftMargin=(width*b.left).toInt();lp.topMargin=(height*b.top).toInt();preview.addView(view,lp)}
     val list=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL};root.addView(ScrollView(a).apply{addView(list)},LinearLayout.LayoutParams(-1,0,1f));list.addView(a.label("Slide text · tap to edit or format",13));boxes.forEach{b->list.addView(a.action(b.fields.joinToString(" "){it.value}.take(150).ifBlank{"Text box"}){chooseRun(b.fields,b.styles)})}
    }
    else->Unit
   }
  };render()
 }
}
