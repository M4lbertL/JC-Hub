package com.jc.hub.data

import java.time.LocalDate

data class FinancePattern(val cycle:String,val count:Int,val regular:Long,val final:Long,val first:String,val last:String,val aligned:Boolean)
/** Candidates, not a claim about the lender's contract. All amounts are integer minor units. */
fun financePatterns(total:Long,first:LocalDate,last:LocalDate,preferred:String="monthly"):List<FinancePattern>{
 require(total in 1..99999999999L){"Enter a positive agreement total"}
 require(last>=first){"Final due date must be on or after the first due date"}
 val candidates=financeCycles.mapNotNull{cycle->
  var index=0
  while(index<600&&financeDueDate(first,cycle,index)<last)index++
  val count=index+1
  if(count>600||total<count)return@mapNotNull null
  val regular=if(count==1)total else minOf((total+count/2)/count,(total-1)/(count-1))
  val remainder=total-regular*(count-1)
  FinancePattern(cycle,count,regular,remainder,first.toString(),last.toString(),financeDueDate(first,cycle,index)==last)
 }
 val order=listOf("monthly","biweekly","weekly","fourweekly","quarterly","semiannual","annual")
 return candidates.sortedWith(compareByDescending<FinancePattern>{it.aligned}.thenByDescending{it.cycle==preferred}.thenBy{order.indexOf(it.cycle)})
}
