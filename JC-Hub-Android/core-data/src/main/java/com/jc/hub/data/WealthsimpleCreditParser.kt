package com.jc.hub.data

import java.math.BigDecimal
import java.time.LocalDate

/** Wealthsimple credit activity: per-row purchase/payment detail and pending badges. */
internal object WealthsimpleCreditParser {
 private val money=Regex("[+\\-−]?\\s*(?:C?\\$)?\\s*[0-9][0-9,]*\\.[0-9]{2}(?:\\s*CAD)?",RegexOption.IGNORE_CASE)
 private data class Row(var description:String,val date:String?,val dateHeading:String,val top:Int,val textHeight:Int,var bottom:Int,var raw:String?=null,var detail:String="",var pending:Boolean=false)
 fun parse(bands:List<List<OcrLine>>,account:BAccount,profile:BProfile,height:Int,sourceIndex:Int,header:String,mismatch:String,anchor:LocalDate?):BankScan {
  require(account.type=="credit"&&profile.account==account.id)
  val rows=mutableListOf<ScanRow>();val fields=mutableMapOf<String,Long>();var current:Row?=null;var date:String?=null;var dateHeading=""
  val filtersBottom=bands.filter{b->b.any{it.text.contains("Quick filters",true)}}.maxOfOrNull{it.maxOf{l->l.bottom}}?:0
  val primaryHeight=bands.flatMap{it}.filter{l->money.containsMatchIn(l.text)&&l.top>filtersBottom}.map{it.height}.sorted().let{if(it.isEmpty())24 else it[it.size/2]}
  fun amount(raw:String)=runCatching{BigDecimal(raw.replace(Regex("[^0-9.]"),"")).movePointRight(2).longValueExact().takeIf{it in 1..99999999999L}}.getOrNull()
  fun finish(){
   val r=current?:return;current=null
   if(r.description.isBlank()&&r.raw==null)return
   val detail=r.detail.trim();val desc=r.description.trim();val both="$desc $detail"
   val purchase=detail.contains(Regex("(?i)\\bpurchase\\b"));val repayment=desc.contains(Regex("(?i)^credit\\s+card\\s+payment\\b"))
   val interest=both.contains(Regex("(?i)interest(?: charge)?|(?:annual|late|overlimit|foreign transaction|service) fee|\\bcard fee\\b"))
   val refund=both.contains(Regex("(?i)\\b(refund|reversal|returned purchase)\\b"))
   val negative=r.raw.orEmpty().contains('-')||r.raw.orEmpty().contains('−')
   val kind=when{repayment->"payment";interest->"expense";refund->"refund";purchase&&negative->"expense";else->"review"}
   val minor=r.raw?.let(::amount)
   val issue=when{
    desc.isBlank()->"Merchant needs review"
    minor==null->"Amount needs review"
    r.date==null->if(isRelativeScanDate(r.dateHeading))"Set screenshot taken-on date to resolve ${r.dateHeading}"else"Date heading is missing — choose a date or include its heading"
    r.bottom>=height-8||r.textHeight<primaryHeight*.6->"Partial row — check the original screenshot"
    kind=="review"->"Unclear card transaction or adjustment — review its type"
    else->""
   }
   rows.add(ScanRow(description=desc.take(240),amount=minor,date=r.date,kind=kind,category=if(interest)"Interest & Fees"else"Other",issue=issue,selected=issue.isEmpty(),sourceIndex=sourceIndex,status=if(r.pending)"pending"else"posted",notes=listOf(if(isRelativeScanDate(r.dateHeading))"Date heading: ${r.dateHeading}"else"",if(detail.isNotBlank())"Bank detail: $detail"else"").filter{it.isNotBlank()}.joinToString("\n")))
  }
  for(band in bands){
   val ordered=band.sortedBy{it.left};val top=band.minOf{it.top};val bottom=band.maxOf{it.bottom};val text=ordered.joinToString(" "){it.text}.trim()
   if(text.contains("Wealthsimple credit card activity",true)||band.any{it.text.contains("Quick filters",true)}||top<=filtersBottom)continue
   val explicit=bdate(text,profile.dateFormat)
   if(explicit!=null||isRelativeScanDate(text)){finish();dateHeading=text;date=screenshotHeadingDate(text,profile.dateFormat,anchor);continue}
   if(text.matches(Regex("(?i)^\\d+\\s+transactions?$"))||text.matches(Regex("(?i)^(type|holdings|quick filters).*$")))continue
   val found=ordered.flatMap{l->money.findAll(l.text).map{l to it.value}}.sortedWith(compareByDescending<Pair<OcrLine,String>>{it.first.height}.thenBy{it.first.top})
   val words=ordered.joinToString(" "){money.replace(it.text,"")}.trim().replace(Regex("(?i)\\bCAD\\b"),"").trim().trim('›','❯','>','‹','<',' ')
   // A pending-count card at the top is not a section containing every row below it.
   if(words.equals("Pending",true)&&found.isEmpty()){
    current?.let{if(top-it.bottom in -30..primaryHeight*3){it.pending=true;it.bottom=bottom}}
    continue
   }
   val subtitle=words.contains(Regex("(?i)^(purchase(?:\\s+pending)?|from\\s*:\\s*.+|interest charge|refund|reversal|(?:annual|late|overlimit|foreign transaction|service|card) fee)(?:\\s+pending)?$"))
   if(subtitle){
    current?.let{r->r.detail=listOf(r.detail,words).filter{it.isNotBlank()}.joinToString(" · ");r.pending=r.pending||words.contains("Pending",true);r.bottom=bottom;if(r.raw==null&&found.isNotEmpty())r.raw=found.first().second}
    continue
   }
   if(found.isNotEmpty()){
    if(words.isBlank()){
     current?.let{if(it.raw==null&&top-it.bottom in -30..primaryHeight*3){it.raw=found.first().second;it.bottom=bottom}}
    }else{
     // Balance summaries above activity are snapshots, not merchant rows.
     val label=when{words.contains("available credit",true)->"Available credit";words.contains("credit limit",true)->"Credit limit";words.contains("minimum payment",true)->"Minimum payment";words.contains("statement balance",true)->"Statement balance";words.contains("current balance",true)||words.equals("Balance",true)->"Amount owed";else->null}
     if(label!=null){found.first().second.let{raw->amount(raw)?.let{fields[label]=it}};continue}
     finish();current=Row(words,date,dateHeading,top,ordered.filter{!money.containsMatchIn(it.text)}.maxOfOrNull{it.height}?:band.maxOf{it.height},bottom,found.first().second)
    }
    continue
   }
   // Retain a merchant line only when an amount follows nearby. Ignore navigation glyphs.
   if(words.isBlank()||words.matches(Regex("(?i)[0-9: /|<>•ilox]+")))continue
   if(current==null&&dateHeading.isNotBlank())current=Row(words,date,dateHeading,top,band.maxOf{it.height},bottom)
   else if(current!=null&&current!!.raw==null&&top-current!!.bottom in 0..primaryHeight*2){current!!.description+=" $words";current!!.bottom=bottom}
   else if(current!=null&&top-current!!.bottom>primaryHeight*2){finish();current=Row(words,date,dateHeading,top,band.maxOf{it.height},bottom)}
  }
  finish();return BankScan(rows,fields,mismatch,header.take(300))
 }
}
