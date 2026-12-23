package com.jc.hub.data

import java.time.LocalDate

/** Apply only an explicitly saved account mapping; never infer the other account from an amount. */
fun applyScanRule(tx:BTx,observedAccount:String,state:BState):BTx {
 val rule=state.rules.filter{it.enabled&&(it.account.isBlank()||it.account==observedAccount)&&tx.description.contains(it.contains,true)}.sortedByDescending{it.account==observedAccount}.firstOrNull()?:return tx
 val kind=if(isBankETransfer(tx.description)||isBankETransfer(tx.notes.substringAfter("Bank detail: ").substringBefore('\n')))"transfer"else rule.kind.ifBlank{tx.kind}
 val direction=rule.direction.ifBlank{tx.direction}.ifBlank{if(kind=="payment")"out"else""}
 val a=state.account(observedAccount);val peer=rule.peer
 return when {
  kind=="payment"&&a.type=="credit"->tx.copy(account=if(peer.isBlank())a.id else peer,to=if(peer.isBlank())""else a.id,kind=kind,category=rule.category,direction="")
  kind=="payment"->tx.copy(account=a.id,to=peer,kind=kind,category=rule.category,direction="")
  kind=="transfer"&&peer.isNotBlank()->{
   val from=if(direction=="in")peer else a.id;val to=if(direction=="in")a.id else peer
   tx.copy(account=from,to=to,kind=if(state.account(to).type=="credit")"payment"else"transfer",category=rule.category,direction="")
  }
  else->tx.copy(account=a.id,to="",kind=kind,category=rule.category,direction=if(kind=="transfer")direction else "")
 }
}
fun scanTransactionIssue(tx:BTx,state:BState,originalIssue:String=""):String=when {
 tx.amount<=0->"Amount needs review"
 runCatching{LocalDate.parse(tx.date)}.isFailure->"Choose a date for this transaction"
 originalIssue.startsWith("Partial row")->originalIssue
 tx.kind=="review"->originalIssue.ifBlank{"Choose transaction type"}
 else->runCatching{state.copy(transactions=listOf(tx)).validate();""}.getOrElse{it.message?:"Check this transaction"}
}
/** Read-only prediction: follows existing opening-date rules and leaves bank snapshots separate. */
fun importBalancePreview(state:BState,rows:List<BTx>,replacedPending:Set<String> = emptySet()):List<Triple<BAccount,Long,Long>> {
 val affected=rows.flatMap{listOf(it.account,it.to)}.filter{it.isNotBlank()}.toSet()
 val next=state.copy(transactions=state.transactions.filterNot{it.id in replacedPending}+rows)
 return state.accounts.filter{it.id in affected}.map{Triple(it,state.balance(it),next.balance(it))}
}
