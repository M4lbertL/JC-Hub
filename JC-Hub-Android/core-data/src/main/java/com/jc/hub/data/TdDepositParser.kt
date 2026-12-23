package com.jc.hub.data

import java.math.BigDecimal
import java.time.LocalDate

/** TD deposit history uses a main amount plus a smaller running balance and payment subtitle. */
internal object TdDepositParser {
 private val money=Regex("[+\\-−]?\\s*(?:C?\\$)?\\s*[0-9][0-9,]*\\.[0-9]{2}")
 private data class Block(var description:String,val date:String?,val status:String,val dateHeading:String,val height:Int,var bottom:Int,var raw:String?=null,var detail:String="")
 fun parse(bands:List<List<OcrLine>>,account:BAccount,profile:BProfile,height:Int,sourceIndex:Int,header:String,mismatch:String,transactionTop:Int,anchor:LocalDate?=null):BankScan {
  require(profile.account==account.id&&account.type!="credit"){"Select this deposit account profile"}
  val fields=mutableMapOf<String,Long>();val rows=mutableListOf<ScanRow>()
  var date:String?=null;var dateHeading="";var status="posted";var current:Block?=null
  val footer=bands.firstOrNull{b->b.any{it.top>transactionTop&&it.text.trim().lowercase()in listOf("home","accounts","move money","rewards","more")}}?.minOf{it.top}?:height
  fun minor(raw:String)=runCatching{BigDecimal(raw.replace(Regex("[^0-9.]"),"")).movePointRight(2).longValueExact().takeIf{it in 0..99999999999L}}.getOrNull()
  fun finish(){
   val b=current?:return;current=null
   val raw=b.raw.orEmpty();val amount=b.raw?.let(::minor);val negative=raw.contains('-')||raw.contains('−')
   val eTransfer=isBankETransfer(b.description)||isBankETransfer(b.detail)
   val transfer=eTransfer||b.detail.equals("Transfer",true)||b.description.contains(Regex("(?i)\\b(?:tfr|transfer|pts\\s+to)\\b"))
   val out=b.description.contains(Regex("(?i)\\b(?:send|sent|outgoing|withdrawal)\\b|tfr\\s*-?\\s*to\\b|\\bpts\\s+to\\b|\\bto:"))
   val incoming=b.description.contains(Regex("(?i)\\b(?:received|incoming|from)\\b|tfr\\s*-?\\s*fr\\b"))
   val direction=if(transfer)if(negative||out)"out"else if(incoming||eTransfer||!negative)"in"else ""else ""
   val investment=b.description.contains(Regex("(?i)\\binv\\b|investment"))
   val preauth=b.detail.contains(Regex("(?i)pre[ -]?auth"))
   val kind=when{transfer->"transfer";investment&&(negative||preauth)->"review";negative||preauth->"expense";else->"income"}
   val issue=when{amount==null||amount==0L->"Amount needs review";b.date==null->if(isRelativeScanDate(b.dateHeading))"Set screenshot taken-on date to resolve ${b.dateHeading}"else"Choose a date for this transaction";b.bottom>footer-15->"Partial row — check the original screenshot";kind=="review"->"Investment debit — choose expense or transfer; optionally remember a rule";else->""}
   rows.add(ScanRow(description=b.description.take(240),amount=amount,date=b.date,kind=kind,issue=issue,selected=issue.isEmpty(),sourceIndex=sourceIndex,status=b.status,direction=direction,notes=listOf(if(isRelativeScanDate(b.dateHeading))"Date heading: ${b.dateHeading}"else"",if(b.detail.isBlank())""else"Bank detail: ${b.detail}").filter{it.isNotBlank()}.joinToString("\n")))
  }
  for(band in bands){
   val ordered=band.sortedBy{it.left};val top=band.minOf{it.top};val bottom=band.maxOf{it.bottom};val text=ordered.joinToString(" "){it.text}.trim()
   if(top>=footer){finish();break}
   val amounts=ordered.flatMap{line->money.findAll(line.text).map{line to it.value}}.sortedWith(compareByDescending<Pair<OcrLine,String>>{it.first.height}.thenBy{it.first.top})
   if(top<transactionTop){
    if(amounts.isNotEmpty()){val raw=amounts.first().second;minor(raw)?.let{value->val label=when{text.contains("available",true)->"Available balance";text.contains("current",true)->"Current balance";else->profile.balanceField};fields.putIfAbsent(label,if(raw.contains('-'))-value else value)}}
    continue
   }
   val foundDate=screenshotHeadingDate(text,profile.dateFormat,anchor)
   if(foundDate!=null||isRelativeScanDate(text)){finish();dateHeading=text;date=foundDate;continue}
   if(text.equals("Posted",true)||text.equals("Pending",true)){finish();status=text.lowercase();date=null;continue}
   if(text.matches(Regex("(?i)^(transactions|search|posted transactions|pending transactions)$")))continue
   val words=ordered.joinToString(" "){money.replace(it.text,"")}.trim().trim('›','❯','>','‹','<',' ')
   val knownSubtitle=words.matches(Regex("(?i)^(e[ -]?(?:transfer|tfr)|transfer|pre[ -]?auth(?:orized)? payment|debit purchase|deposit|bill payment|purchase|fee)$"))
   val block=current
   val detail=knownSubtitle&&block!=null&&(band.maxOf{it.height}<block.height*.86||words!=words.uppercase()&&top-block.bottom in -20..block.height*2)
   if(detail){
    if(block!=null){block.detail=words;block.bottom=bottom
     if(block.raw==null&&amounts.firstOrNull()?.first?.height?.let{it>=block.height*.85}==true)block.raw=amounts.first().second}
    continue
   }
   if(words.isBlank()){
    // Once the main amount is found, later amount-only lines are running balances.
    if(block!=null&&block.raw==null&&amounts.isNotEmpty()&&top-block.bottom in -20..100&&amounts.first().first.height>=block.height*.85){block.raw=amounts.first().second;block.bottom=bottom}
    continue
   }
   if(amounts.isEmpty()&&block!=null&&block.raw==null&&top-block.bottom in 0..block.height*2){block.description+=" $words";block.bottom=bottom;continue}
   finish();current=Block(words,date,status,dateHeading,ordered.filter{money.find(it.text)==null}.maxOfOrNull{it.height}?:band.maxOf{it.height},bottom,amounts.firstOrNull()?.second)
  }
  finish()
  return BankScan(rows,fields,mismatch,header.take(300))
 }
}
fun isBankETransfer(description:String)=description.contains(Regex("(?i)\\b(?:e[\\s-]*(?:transfer|tfr)|interac[\\s-]*(?:e[\\s-]*)?transfer)\\b"))
