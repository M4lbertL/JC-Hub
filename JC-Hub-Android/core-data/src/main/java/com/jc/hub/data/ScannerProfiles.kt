package com.jc.hub.data

import java.time.LocalDate

fun resolvedScannerLayout(a:BAccount,p:BProfile):String=if(p.layout!="auto")p.layout else when(bankGroupKey(a.bank)){
 "td"->if(a.type=="credit")"td_credit"else"td_deposit"
 "wealthsimple"->if(a.type=="credit")"ws_credit"else"ws_spending"
 else->"generic"
}
fun scannerLayoutName(layout:String)=when(layout){"td_credit"->"TD Credit";"td_deposit"->"TD Chequing / Savings";"ws_credit"->"Wealthsimple Credit";"ws_spending"->"Wealthsimple Spending / Chequing";"auto"->"Use selected account institution";else->"Other bank · review first"}
fun accountPickerLabel(a:BAccount,accounts:List<BAccount> = emptyList()):String {
 fun base(v:BAccount):String= listOf(v.bank.trim().ifBlank{"Institution not set"},v.name,when(v.type){"credit"->"Credit card";"chequing"->"Chequing";"savings"->"Savings";else->"Cash"}).distinctBy{it.lowercase()}.joinToString(" · ")+if(v.last4.isBlank())" · ${v.currency}"else" · ••${v.last4} · ${v.currency}"
 val label=base(a);val identical=accounts.filter{base(it)==label}
 return label+if(identical.size>1)" · ${identical.indexOfFirst{it.id==a.id}+1}"else""
}
fun isRelativeScanDate(text:String)=text.trim().lowercase()in listOf("today","yesterday")
fun screenshotHeadingDate(text:String,format:String,anchor:LocalDate?):String?=when(text.trim().lowercase()){
 "today"->anchor?.toString();"yesterday"->anchor?.minusDays(1)?.toString();else->bdate(text,format)
}
fun parseOriginalCaptureDate(raw:String?):String?=raw?.take(10)?.replace(':','-')?.takeIf{runCatching{LocalDate.parse(it)}.isSuccess}
fun BankScan.withScreenshotDate(date:LocalDate?):BankScan=if(date==null)this else copy(rows=rows.map{row->row.copy(notes=listOf("Screenshot taken on: $date",row.notes).filter{it.isNotBlank()}.joinToString("\n"))})
