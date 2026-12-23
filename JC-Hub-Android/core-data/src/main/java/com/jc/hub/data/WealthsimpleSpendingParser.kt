package com.jc.hub.data

import java.math.BigDecimal
import java.time.LocalDate

/** Spending activity has a large primary amount and a smaller balance beside the subtitle. */
internal object WealthsimpleSpendingParser {
 private val money=Regex("[+\\-−]?\\s*(?:C?\\$)?\\s*[0-9][0-9,]*\\.[0-9]{2}(?:\\s*CAD)?",RegexOption.IGNORE_CASE)
 private val detail=Regex("(?i)^(interac\\s+e[ -]?transfer|e[ -]?transfer|credit card payment|direct deposit|purchase|debit purchase|bill payment|pre[ -]?authorized (?:debit|payment)|interest|interest payment|refund|reversal|transfer|deposit|withdrawal|fee)(?:\\s+pending)?$")
 private data class Block(var description:String,val date:String?,val heading:String,val height:Int,var bottom:Int,var raw:String?=null,var detail:String="",var pending:Boolean=false)
 private fun minor(raw:String)=runCatching{BigDecimal(raw.replace(Regex("[^0-9.]"),"")).movePointRight(2).longValueExact().takeIf{it in 1..99999999999L}}.getOrNull()
 fun parse(bands:List<List<OcrLine>>,account:BAccount,profile:BProfile,imageHeight:Int,sourceIndex:Int,header:String,mismatch:String,anchor:LocalDate?):BankScan {
  require(account.type!="credit"&&profile.account==account.id)
  val rows=mutableListOf<ScanRow>();var current:Block?=null;var date:String?=null;var heading=""
  val filtersBottom=bands.filter{b->b.any{it.text.contains("Quick filters",true)||it.text.contains("Spending activity",true)}}.maxOfOrNull{b->b.maxOf{it.bottom}}?:0
  fun finish(){
   val b=current?:return;current=null
   val desc=b.description.trim();if(desc.isBlank())return
   val raw=b.raw.orEmpty();val amount=b.raw?.let(::minor);val negative=raw.contains('-')||raw.contains('−')
   val etransfer=isBankETransfer(desc)||isBankETransfer(b.detail)
   val repayment=b.detail.contains("credit card payment",true)||desc.matches(Regex("(?i).*credit card payment.*"))
   val transfer=etransfer||repayment||b.detail.equals("Transfer",true)||desc.contains(Regex("(?i)\\btransfer (?:to|from)\\b"))
   val refund=b.detail.contains(Regex("(?i)refund|reversal"))
   // A card repayment from spending is a money-out transfer until the user explicitly links its card.
   val kind=when{repayment&&!negative->"review";transfer->"transfer";refund&&!negative->"refund";negative->"expense";b.detail.contains("interest",true)->"interest";b.detail.contains("direct deposit",true)||b.detail.equals("Deposit",true)->"income";else->"review"}
   val direction=if(transfer)if(negative)"out"else"in"else""
   val issue=when{amount==null->"Amount needs review — include the main amount, not the running balance";b.date==null->if(isRelativeScanDate(b.heading))"Set screenshot taken-on date to resolve ${b.heading}"else"Date heading is missing — choose a date or include its heading";b.bottom>=imageHeight-8->"Partial row — check the original screenshot";repayment&&!negative->"Credit repayment direction is unclear — review this row";kind=="review"->"Transaction type is uncertain — review this row";else->""}
   rows.add(ScanRow(description=desc.take(240),amount=amount,date=b.date,kind=kind,issue=issue,selected=issue.isEmpty(),sourceIndex=sourceIndex,status=if(b.pending)"pending"else"posted",direction=direction,notes=listOf(if(isRelativeScanDate(b.heading))"Date heading: ${b.heading}"else"",if(b.detail.isNotBlank())"Bank detail: ${b.detail}"else"",if(repayment)"Credit repayment: money-out transfer; link the destination card only if known."else"").filter{it.isNotBlank()}.joinToString("\n")))
  }
  for(band in bands){
   val ordered=band.sortedBy{it.left};val top=band.minOf{it.top};val bottom=band.maxOf{it.bottom};val text=ordered.joinToString(" "){it.text}.trim()
   if(top<=filtersBottom)continue
   val parsedDate=screenshotHeadingDate(text,profile.dateFormat,anchor)
   if(parsedDate!=null||isRelativeScanDate(text)){finish();heading=text;date=parsedDate;continue}
   if(text.matches(Regex("(?i)^(home|accounts|activity|move money|rewards|more)$"))){finish();break}
   if(text.matches(Regex("(?i)^(quick filters|type|holdings|spending activity|\\d+ transactions?).*$")))continue
   val amounts=ordered.flatMap{l->money.findAll(l.text).map{l to it.value}}.sortedWith(compareByDescending<Pair<OcrLine,String>>{it.first.height}.thenBy{it.first.top})
   val words=ordered.joinToString(" "){if(it.text.trim() in listOf("-","−","+"))""else money.replace(it.text,"")}.replace(Regex("(?i)\\bCAD\\b"),"").trim().trim('›','❯','>','‹','<',' ')
   val block=current
   if(words.equals("Pending",true)){if(block!=null&&top-block.bottom in -30..block.height*2){block.pending=true;block.bottom=bottom};continue}
   if(detail.matches(words)){
    if(block!=null){block.detail=words;block.pending=block.pending||words.contains("Pending",true);block.bottom=bottom}
    // The money next to this subtitle is ALWAYS a running balance, never a primary amount.
    continue
   }
   if(words.isBlank()){
    // A detached primary amount may be read after its merchant. Never promote the smaller balance.
    if(block!=null&&block.raw==null&&amounts.size==1&&top-block.bottom in -30..block.height&&amounts.first().first.height>=block.height*.85){block.raw=amounts.first().second;block.bottom=bottom}
    continue
   }
   if(words.matches(Regex("[0-9: /|<>•ilox]+")))continue
   if(block!=null&&block.raw==null&&amounts.isEmpty()&&top-block.bottom in 0..block.height){block.description+=" $words";block.bottom=bottom;continue}
   finish()
   val descHeight=ordered.filter{money.find(it.text)==null}.maxOfOrNull{it.height}?:band.maxOf{it.height}
   val primary=amounts.firstOrNull{it.first.height>=descHeight*.85}
   val raw=primary?.second?.let{if(ordered.any{l->l.text.trim() in listOf("-","−")}&&!it.contains('-')&&!it.contains('−'))"-$it"else it}
   current=Block(words,date,heading,descHeight,bottom,raw)
  }
  finish()
  // Per-row running balances aren't account snapshots; importing history must not overwrite the opening balance.
  return BankScan(rows,emptyMap(),mismatch,header.take(300))
 }
}
