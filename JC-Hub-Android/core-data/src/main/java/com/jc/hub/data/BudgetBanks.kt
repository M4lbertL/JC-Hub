package com.jc.hub.data

import java.util.Locale

/** Only display grouping is shared. IDs, currencies, ledgers and scanner profiles stay per account. */
fun bankGroupKey(bank:String):String {
 val clean=bank.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+")," ").trim()
 return when {
  clean.matches(Regex("td(?: canada trust| bank)?"))||clean.startsWith("toronto dominion")->"td"
  clean in listOf("rbc","royal bank","royal bank of canada")->"rbc"
  clean in listOf("bmo","bank of montreal")->"bmo"
  clean in listOf("scotiabank","bank of nova scotia")->"scotiabank"
  else->clean.ifBlank{"unassigned"}
 }
}
data class BBankGroup(val key:String,val name:String,val accounts:List<BAccount>)
fun bankGroups(accounts:List<BAccount>):List<BBankGroup> = accounts.groupBy{bankGroupKey(it.bank)}.map{(key,rows)->
 BBankGroup(key,when(key){"td"->"TD";"rbc"->"RBC";"bmo"->"BMO";"scotiabank"->"Scotiabank";"unassigned"->"Other accounts";else->rows.first().bank.trim()},rows)
}
fun bankNet(state:BState,accounts:List<BAccount>,currency:String):Long=accounts.filter{it.currency==currency}.sumOf{state.recorded(it)*(if(it.type=="credit")-1 else 1)}
