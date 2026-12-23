package com.jc.hub.data

import java.time.*
import java.time.format.*
import java.util.Locale
import java.math.BigDecimal
import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*
import org.json.*

fun bdate(value:String,format:String="MMM d, yyyy"):String?{
 val clean=value.trim().replace(Regex("(?i)^(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday),?\\s+"),"").replace(",","").replace(Regex("\\s+")," ")
 val formats=listOf("yyyy-MM-dd",format.replace(",",""),"MMMM d yyyy","MMM d yyyy","d MMMM yyyy","d MMM yyyy")
 return formats.firstNotNullOfOrNull{runCatching{LocalDate.parse(clean,DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it.replace("yyyy","uuuu")).toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)).toString()}.getOrNull()}
}
fun txKey(t:BTx)=listOf(t.account,t.to,t.date,t.amount.toString(),t.kind,t.direction,t.description.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"),"")).joinToString("|")
fun pendingMatch(t:BTx,existing:List<BTx>):BTx?=existing.filter{
 it.account==t.account&&it.to==t.to&&it.amount==t.amount&&it.kind==t.kind&&it.direction==t.direction&&it.status=="pending"&&t.status=="posted"&&
 it.description.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"),"")==t.description.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"),"")&&
 runCatching{kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(it.date),LocalDate.parse(t.date)))<=7}.getOrDefault(false)
}.singleOrNull()

data class OcrLine(val text:String,val left:Int,val top:Int,val right:Int,val bottom:Int){val center get()=(top+bottom)/2f;val height get()=(bottom-top).coerceAtLeast(1)}
data class ScanRow(val id:String=bid(),val description:String,val amount:Long?,val date:String?,val kind:String,val category:String="Other",val issue:String="",val selected:Boolean=true,val source:String="Bank screenshot",val sourceIndex:Int=0,val status:String="posted",val to:String="",val notes:String="",val direction:String=""){
 fun tx(account:String)=BTx(id=id,account=account,date=requireNotNull(date){"Choose a date"},description=description,amount=requireNotNull(amount){"Enter an amount"},kind=kind,category=category,source=source,status=status,to=to,notes=notes,direction=direction)
}
data class BankScan(val rows:List<ScanRow>,val fields:Map<String,Long>,val mismatch:String="",val header:String="")

/** Spatial rows, not raw OCR line order: small running balances are deliberately ignored. */
object BankScreenshotParser{
 private val money=Regex("[+\\-−]?\\s*(?:C?\\$)?\\s*[0-9][0-9,]*\\.[0-9]{2}")
 fun parse(lines:List<OcrLine>,account:BAccount,profile:BProfile,imageHeight:Int,sourceIndex:Int=0,screenshotDate:LocalDate?=null):BankScan{
  val sorted=lines.map{it.copy(text=it.text.replace('−','-').replace('–','-').replace('—','-'))}.filter{it.text.isNotBlank()}.sortedBy{it.center};val bands=mutableListOf<MutableList<OcrLine>>()
  for(line in sorted){val prev=bands.lastOrNull();if(prev!=null&&kotlin.math.abs(prev.map{it.center}.average()-line.center)<=minOf(prev.maxOf{it.height},line.height)*.65)prev.add(line)else bands.add(mutableListOf(line))}
  val heading=sorted.firstOrNull{it.text.trim().equals("Transactions",true)}
  val activityTitle=sorted.firstOrNull{it.text.contains("Spending activity",true)||it.text.contains("Wealthsimple credit card activity",true)}
  val header=if(activityTitle!=null)sorted.filter{it.top<=activityTitle.top}.joinToString(" "){it.text}else sorted.takeWhile{if(heading!=null)it.top<heading.top else bdate(it.text,profile.dateFormat)==null&&!isRelativeScanDate(it.text)}.joinToString(" "){it.text}
  require(profile.account==account.id){"Scanner profile belongs to a different account"}
  val layout=resolvedScannerLayout(account,profile)
  val tdCard=account.type=="credit"&&layout=="td_credit"
  val tdDeposit=account.type!="credit"&&layout=="td_deposit"
  val creditHeader=if(layout=="ws_spending")header.contains("credit card activity",true)else header.contains(Regex("(?i)credit|visa|mastercard|american express"))
  val last4=Regex("(?:[•*]{2,}|ending(?: in)?)\\s*([0-9]{4})",RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)
  fun bankTag(text:String):String?=listOf("TD" to "(?i)\\bTD\\b|toronto.*dominion", "RBC" to "(?i)\\bRBC\\b|royal bank", "CIBC" to "(?i)\\bCIBC\\b", "BMO" to "(?i)\\bBMO\\b|bank of montreal", "Scotiabank" to "(?i)scotiabank|bank of nova scotia", "Wealthsimple" to "(?i)wealthsimple").firstOrNull{text.contains(Regex(it.second))}?.first
  val headerBank=bankTag(header);val accountBank=bankTag(account.bank)
  val expectedBank=when(layout){"td_credit","td_deposit"->"TD";"ws_credit","ws_spending"->"Wealthsimple";else->null}
  val mismatch=when{
   expectedBank!=null&&accountBank!=null&&expectedBank!=accountBank->"The saved parser does not match the selected account institution"
   expectedBank!=null&&headerBank!=null&&expectedBank!=headerBank->"This screenshot is from $headerBank, but the selected parser is for $expectedBank"
   headerBank!=null&&accountBank!=null&&headerBank!=accountBank->"This is a $headerBank screenshot, but ${account.bank} is selected"
   headerBank!=null&&headerBank!="TD"&&profile.layout.startsWith("td_")->"The saved TD layout does not match this bank screenshot"
   last4!=null&&account.last4.isNotBlank()&&last4!=account.last4->"The screenshot's account ending does not match ${account.name}"
   (header.contains("chequing",true)||header.contains("spending activity",true))&&account.type=="credit"->"This is a chequing screenshot, but a credit account is selected"
   creditHeader&&account.type!="credit"->"This is a credit screenshot, but a cash account is selected"
   header.contains("savings",true)&&account.type!="savings"->"This is a savings screenshot; select its savings account"
   else->""
  }
  if(layout=="ws_spending")return WealthsimpleSpendingParser.parse(bands,account,profile,imageHeight,sourceIndex,header,mismatch,screenshotDate).withScreenshotDate(screenshotDate)
  if(layout=="ws_credit")return WealthsimpleCreditParser.parse(bands,account,profile,imageHeight,sourceIndex,header,mismatch,screenshotDate).withScreenshotDate(screenshotDate)
  if(tdDeposit)return TdDepositParser.parse(bands,account,profile,imageHeight,sourceIndex,header,mismatch,heading?.top?:sorted.firstOrNull{bdate(it.text,profile.dateFormat)!=null||isRelativeScanDate(it.text)}?.top?:0,screenshotDate).withScreenshotDate(screenshotDate)
  val fields=mutableMapOf<String,Long>();val rows=mutableListOf<ScanRow>();var date:String?=null;var description="";var descBottom=0;var status="posted"
  val transactionTop=heading?.top?:sorted.firstOrNull{bdate(it.text,profile.dateFormat)!=null||isRelativeScanDate(it.text)}?.top?:imageHeight
  val contentBottom=sorted.firstOrNull{it.top>transactionTop&&it.text.lowercase() in listOf("move money","rewards") }?.top?.minus(15)?:imageHeight
  fun minor(raw:String)=runCatching{BigDecimal(raw.replace(Regex("[^0-9.]"),"")).movePointRight(2).longValueExact().takeIf{it in 0..99999999999L}}.getOrNull()
  for(band in bands){
   val text=band.sortedBy{it.left}.joinToString(" "){it.text}.trim()
   // Footer headings end the visible transaction section. They are never merchants.
   if(text.matches(Regex("(?i)^(current statement|previous statement|statement summary|home|accounts|move money|rewards|more)$"))&&band.minOf{it.top}>transactionTop)break
   if(text.equals("Posted",true)||text.equals("Pending",true)){status=text.lowercase();date=null;description="";continue}
   val foundDate=screenshotHeadingDate(text,profile.dateFormat,screenshotDate)
   if(foundDate!=null||isRelativeScanDate(text)){date=foundDate;description="";continue}
   val amounts=band.flatMap{line->money.findAll(line.text).map{Triple(line,it.value,it.range)}}.sortedWith(compareBy({it.first.top},{-it.first.height}))
   if(band.minOf{it.top}<transactionTop||date==null){
    if(band.minOf{it.top}<transactionTop&&amounts.isNotEmpty()){
     val value=minor(amounts.first().second)
     if(value!=null){val label=when{ text.contains("available credit",true)->"Available credit";text.contains("credit limit",true)->"Credit limit";text.contains("statement",true)->"Statement balance";text.contains("minimum",true)->"Minimum payment";text.contains("available",true)->"Available balance";text.contains("current",true)->"Current balance";else->if(tdCard&&account.type=="credit")"Amount owed"else profile.balanceField};fields.putIfAbsent(label,if(amounts.first().second.contains(Regex("[-−]")))-value else value)}
    }
    continue
   }
   if(band.minOf{it.top}>=contentBottom)continue
   if(text.matches(Regex("(?i)^(transactions|home|accounts|move money|rewards|more|search|balance|available credit|credit limit).*$")))continue
   val words=band.filter{line->!line.text.trim().matches(Regex("[+\\-−]?\\s*C?\\$?\\s*[0-9][0-9,]*\\.[0-9]{2}"))}.joinToString(" "){money.replace(it.text,"")}.trim().trim('›','❯','>','‹','<',' ')
   if(amounts.isEmpty()){
    if(words.isNotBlank()){description=words;descBottom=band.maxOf{it.bottom}}
    continue
   }
   // An amount-only line after a transaction is its running balance, not another row.
   val merchant=words.ifBlank{if(description.isNotBlank()&&band.minOf{it.top}-descBottom in -20..100)description else ""}
   if(merchant.isBlank())continue
   val raw=amounts.first().second;val amount=minor(raw);val negative=raw.contains('-')||raw.contains('−');val signed=negative||raw.contains('+')
   val normalized=merchant.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"),"")
   // The acknowledgement identifies a repayment even if OCR drops the minus or header.
   val cardPayment=account.type=="credit"&&normalized.matches(Regex("paymentthankyou[0-9]*"))
   val transferWords=isBankETransfer(merchant)||merchant.contains(Regex("(?i)\\b(?:transfer|tfr|e-transfer|etransfer)\\b"))
   val explicitRefund=negative&&merchant.contains(Regex("(?i)\\b(refund|reversal|returned purchase)\\b"))
   val direction=if(transferWords&&account.type!="credit")when{
    merchant.contains(Regex("(?i)tfr\\s*-?\\s*fr\\b|\\b(received|incoming|deposit|from)\\b"))->"in"
    merchant.contains(Regex("(?i)tfr\\s*-?\\s*to\\b|\\b(sent|outgoing|withdrawal|to)\\b"))->"out"
    negative||merchant.contains(Regex("(?i)\\b(send|sent)\\b"))->"out";isBankETransfer(merchant)->"in";raw.contains('+')||tdDeposit||profile.unsigned=="money_in"->"in";else->""
   }else ""
   val otherPayment=merchant.contains(Regex("(?i)\\b(payment|pmt)\\b"))
   val kind=when{cardPayment->"payment";account.type=="credit"&&explicitRefund->"refund";transferWords&&account.type!="credit"->"transfer";otherPayment&&account.type=="credit"->"review";account.type=="credit"->if(negative)"review"else if(tdCard||profile.unsigned=="purchase"||signed)"expense"else"review";negative->"expense";tdDeposit||profile.unsigned=="money_in"||signed->"income";else->"review"}
   val partial=band.maxOf{it.bottom}>contentBottom-20
   val issue=when{partial->"Partial row — check the original screenshot";amount==null||amount==0L->"Amount needs review";kind=="transfer"&&direction.isEmpty()->"Transfer recognized — choose money in or money out";kind=="review"->"Transaction type is uncertain — review this row";else->""}
   rows.add(ScanRow(description=merchant.take(240),amount=amount,date=date,kind=kind,issue=issue,selected=issue.isEmpty(),sourceIndex=sourceIndex,status=status,direction=direction));description=""
  }
  return BankScan(rows,fields,mismatch,header.take(300)).withScreenshotDate(screenshotDate)
 }
}

object BudgetCsv{
 fun parse(text:String):List<List<String>>{
  require(text.length<=10_000_000){"CSV is too large"};val first=text.lineSequence().firstOrNull().orEmpty();val delimiter=when{first.count{it=='\t'}>first.count{it==','}->'\t';first.count{it==';'}>first.count{it==','}->';';else->','}
  val out=mutableListOf<List<String>>();val row=mutableListOf<String>();val field=StringBuilder();var quoted=false;var i=0
  fun endField(){row.add(field.toString());field.setLength(0)}
  fun endRow(){endField();if(row.any{it.isNotEmpty()})out.add(row.toList());row.clear();require(out.size<=10001){"Maximum 10,000 rows per import"}}
  while(i<text.length){val ch=text[i];when{ch=='"'->{if(quoted&&i+1<text.length&&text[i+1]=='"'){field.append('"');i++}else{require(quoted||field.isEmpty()){"Unexpected quote in CSV"};quoted=!quoted}};ch==delimiter&&!quoted->endField();(ch=='\n'||ch=='\r')&&!quoted->{endRow();if(ch=='\r'&&i+1<text.length&&text[i+1]=='\n')i++};else->field.append(ch)};i++}
  require(!quoted){"Unclosed CSV quote"};if(field.isNotEmpty()||row.isNotEmpty())endRow();return out
 }
 data class Mapping(val date:Int=0,val description:Int=1,val amount:Int=2,val debit:Int=-1,val credit:Int=-1,val kind:Int=-1,val category:Int=-1,val status:Int=-1,val to:Int=-1,val currency:Int=-1,val notes:Int=-1,val format:String="yyyy-MM-dd",val direction:Int=-1)
 fun rows(table:List<List<String>>,mapping:Mapping,account:BAccount,state:BState):List<ScanRow> = table.drop(1).mapIndexed{i,row->
  fun cell(n:Int)=row.getOrNull(n)?.trim().orEmpty()
  val amountText=if(mapping.debit>=0||mapping.credit>=0){val debit=cell(mapping.debit);if(debit.isNotBlank()&&runCatching{BigDecimal(debit.replace(",","" )).compareTo(BigDecimal.ZERO)!=0}.getOrDefault(false))"-$debit"else cell(mapping.credit)}else cell(mapping.amount)
  val amount=runCatching{bamount(amountText.replace(Regex("[-−+]"),""))}.getOrNull()
  val date=bdate(cell(mapping.date),mapping.format);val desc=cell(mapping.description)
  val explicit=cell(mapping.kind).lowercase();val kind=if(explicit.isNotBlank())explicit else if(amountText.contains('-')||amountText.contains('−'))"expense"else if(account.type=="credit")"review"else"income"
  val status=cell(mapping.status).lowercase().ifBlank{"posted"};val target=cell(mapping.to);val direction=cell(mapping.direction).lowercase()
  val issue=when{status !in listOf("posted","pending")->"Choose Posted or Pending status";date==null->"Invalid date on CSV row ${i+2}";desc.isBlank()->"Missing description";amount==null->"Invalid amount";cell(mapping.currency).isNotBlank()&&cell(mapping.currency)!=account.currency->"Currency does not match account";kind in listOf("transfer","payment")&&!(kind=="payment"&&account.type=="credit"&&target.isBlank())&&!(kind=="transfer"&&account.type!="credit"&&target.isBlank()&&direction in listOf("in","out"))&&(state.accounts.none{it.id==target&&it.id!=account.id&&it.currency==account.currency&&((kind=="payment")== (it.type=="credit"))}||account.type=="credit")->"Choose the destination account in manual entry";kind !in listOf("expense","income","refund","interest","transfer","payment")->"Choose transaction type";else->""}
  ScanRow(description=desc,amount=amount,date=date,kind=kind,category=cell(mapping.category).ifBlank{"Other"},issue=issue,selected=issue.isEmpty(),source="CSV import",status=status,to=target.takeIf{kind in listOf("transfer","payment")}.orEmpty(),notes=cell(mapping.notes),direction=direction)
 }
 private fun quote(s:String):String="\""+s.replace("\"","\"\"")+"\""
 private fun safe(s:String)=if(s.firstOrNull()in listOf('=','+','-','@','\t','\r'))"'$s"else s
 fun export(s:BState,accountId:String="",from:String="0000-01-01",to:String="9999-12-31"):String{
  val header=listOf("date","description","amount","kind","category","status","account_name","account_id","to_account_id","currency","notes","direction")
  val rows=s.transactions.filter{(accountId.isBlank()||it.account==accountId||it.to==accountId)&&it.date>=from&&it.date<=to}.sortedByDescending{it.date}.map{t->val a=s.account(t.account);listOf(t.date,safe(t.description),BigDecimal.valueOf(t.amount*(if(t.kind=="expense")-1 else 1),2).toPlainString(),t.kind,safe(t.category),t.status,safe(a.name),a.id,t.to,a.currency,safe(t.notes),t.direction)}
  return (listOf(header)+rows).joinToString("\r\n"){it.joinToString(",",transform=::quote)}
 }
}

data class BackupSelection(val accounts:Boolean=true,val transactions:Boolean=true,val categories:Boolean=true,val rules:Boolean=true,val profiles:Boolean=true,val bills:Boolean=true,val settings:Boolean=true,val financing:Boolean=true,val subscriptions:Boolean=true)
object BudgetBackup{
 private val random=SecureRandom()
 fun encrypt(text:String,password:CharArray):ByteArray{
  require(password.size>=8){"Use a backup password with at least 8 characters"};require(text.toByteArray().size<=20_000_000)
  val salt=ByteArray(16).also(random::nextBytes);val nonce=ByteArray(12).also(random::nextBytes);val spec=PBEKeySpec(password,salt,210000,256)
  val key=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
  try{val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce));cipher.updateAAD("JCB1".toByteArray());return "JCB1".toByteArray()+salt+nonce+cipher.doFinal(text.toByteArray(Charsets.UTF_8))}finally{key.fill(0)}
 }
 fun decrypt(bytes:ByteArray,password:CharArray):String{
  require(bytes.size in 48..20_100_000&&bytes.copyOfRange(0,4).contentEquals("JCB1".toByteArray())){"Not a supported encrypted Budget backup"}
  val spec=PBEKeySpec(password,bytes.copyOfRange(4,20),210000,256);val key=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
  try{val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,bytes.copyOfRange(20,32)));c.updateAAD("JCB1".toByteArray());return String(c.doFinal(bytes.copyOfRange(32,bytes.size)),Charsets.UTF_8)}catch(e:AEADBadTagException){throw IllegalArgumentException("Wrong password or damaged backup")}finally{key.fill(0)}
 }
 fun restore(old:BState,incoming:BState,selection:BackupSelection,replace:Boolean):BState{
  fun <T> merge(a:List<T>,b:List<T>,key:(T)->String)=if(replace)b else a+b.filter{v->a.none{key(it)==key(v)}}
  val accounts=if(selection.accounts)merge(old.accounts,incoming.accounts){it.id}else old.accounts
  val tx=if(selection.transactions)merge(old.transactions,incoming.transactions){it.id}else old.transactions
  return old.copy(financeAccounts=if(selection.financing)merge(old.financeAccounts,incoming.financeAccounts){it.id}else old.financeAccounts,subscriptions=if(selection.subscriptions)merge(old.subscriptions,incoming.subscriptions){it.id}else old.subscriptions,statements=if(selection.accounts)merge(old.statements,incoming.statements){it.account+"|"+it.closed}.filter{st->accounts.any{it.id==st.account}}else old.statements,financing=if(selection.financing)merge(old.financing,incoming.financing){it.id}else old.financing,monthPlans=if(selection.financing)merge(old.monthPlans,incoming.monthPlans){it.currency+it.month}else old.monthPlans,accounts=accounts,transactions=tx,categories=if(selection.categories)merge(old.categories,incoming.categories){it.currency+"|"+it.name.lowercase()}else old.categories,rules=if(selection.rules)merge(old.rules,incoming.rules){it.id}else old.rules,profiles=if(selection.profiles)merge(old.profiles,incoming.profiles){it.account}else old.profiles,bills=if(selection.bills)merge(old.bills,incoming.bills){it.id}else old.bills,limits=if(selection.categories){if(replace)incoming.limits else incoming.limits+old.limits}else old.limits,settings=if(selection.settings)incoming.settings.copy(biometric=old.settings.biometric)else old.settings,batches=old.batches).validate()
 }
}
