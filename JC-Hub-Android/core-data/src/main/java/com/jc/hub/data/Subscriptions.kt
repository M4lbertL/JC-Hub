package com.jc.hub.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

val subscriptionCycles=listOf("weekly","biweekly","monthly","quarterly","semiannual","annual")
val subscriptionStatuses=listOf("active","paused","cancelled")
data class BSubscription(val id:String=bid(),val name:String,val currency:String="CAD",val amount:Long,val cycle:String="monthly",val nextDate:String,
    val annualFee:Long=0,val annualDate:String="",val status:String="active",val account:String="",val reminder:Boolean=false,val daysBefore:Int=3,val notes:String="",val trialEnd:String="",val trialReminder:Boolean=false,val trialDaysBefore:Int=3,val priceHistory:List<BSubscriptionPrice> = emptyList())
data class BSubscriptionPrice(val id:String=bid(),val effective:String,val amount:Long,val currency:String,val cycle:String,val annualFee:Long)
data class SubscriptionCharge(val subscription:String,val name:String,val component:String,val date:String,val amount:Long,val currency:String)
fun BSubscription.annualEstimate():Long=amount*when(cycle){"weekly"->52;"biweekly"->26;"monthly"->12;"quarterly"->4;"semiannual"->2;else->1}+annualFee
fun BSubscription.monthlyEstimate():Long=(annualEstimate()+6)/12

private fun cycleDate(anchor:LocalDate,cycle:String,n:Long):LocalDate=when(cycle){
    "weekly"->anchor.plusWeeks(n);"biweekly"->anchor.plusWeeks(n*2);"monthly"->anchor.plusMonths(n)
    "quarterly"->anchor.plusMonths(n*3);"semiannual"->anchor.plusMonths(n*6);else->anchor.plusYears(n)
}
private fun firstCycle(anchor:LocalDate,cycle:String,from:LocalDate):Long{
    if(anchor>=from)return 0
    val units=when(cycle){
        "weekly"->ChronoUnit.DAYS.between(anchor,from)/7
        "biweekly"->ChronoUnit.DAYS.between(anchor,from)/14
        "monthly"->ChronoUnit.MONTHS.between(anchor,from)
        "quarterly"->ChronoUnit.MONTHS.between(anchor,from)/3
        "semiannual"->ChronoUnit.MONTHS.between(anchor,from)/6
        else->ChronoUnit.YEARS.between(anchor,from)
    }
    var n=units.coerceAtLeast(0)
    while(cycleDate(anchor,cycle,n)<from)n++
    return n
}
fun BSubscription.nextCharges(today:LocalDate=LocalDate.now()):List<SubscriptionCharge>{
    if(status!="active")return emptyList()
    val result=mutableListOf<SubscriptionCharge>()
    if(amount>0){val anchor=LocalDate.parse(nextDate);val n=firstCycle(anchor,cycle,today);result+=SubscriptionCharge(id,name,"regular",cycleDate(anchor,cycle,n).toString(),amount,currency)}
    if(annualFee>0){val anchor=LocalDate.parse(annualDate);val n=firstCycle(anchor,"annual",today);result+=SubscriptionCharge(id,name,"annual",cycleDate(anchor,"annual",n).toString(),annualFee,currency)}
    return result.sortedBy{it.date}
}
fun BSubscription.chargesBetween(from:LocalDate,through:LocalDate):List<SubscriptionCharge>{
    require(!through.isBefore(from)&&ChronoUnit.DAYS.between(from,through)<=3660){"Choose a range of up to ten years"}
    if(status!="active")return emptyList()
    val result=mutableListOf<SubscriptionCharge>()
    fun add(component:String,value:Long,date:String,frequency:String){
        if(value==0L)return
        val anchor=LocalDate.parse(date);var n=firstCycle(anchor,frequency,from)
        while(true){val current=cycleDate(anchor,frequency,n++);if(current>through)break;result+=SubscriptionCharge(id,name,component,current.toString(),value,currency)}
    }
    add("regular",amount,nextDate,cycle);add("annual",annualFee,annualDate,"annual")
    return result.sortedBy{it.date}
}
fun BState.validateSubscriptions(){
    require(subscriptions.size<=500&&subscriptions.map{it.id}.distinct().size==subscriptions.size){"Duplicate or too many subscriptions"}
    subscriptions.forEach{s->
        require(s.id.isNotBlank()&&s.id.length<=120&&s.name.isNotBlank()&&s.name.length<=120&&s.currency in budgetCurrencies&&s.cycle in subscriptionCycles&&s.status in subscriptionStatuses)
        require(s.amount in 0..99999999999L&&s.annualFee in 0..99999999999L&&(s.amount>0||s.annualFee>0||s.trialEnd.isNotBlank())&&s.daysBefore in 0..30&&s.notes.length<=20000){"Enter a regular amount or annual fee"}
        if(s.trialEnd.isNotBlank()){LocalDate.parse(s.trialEnd);if(s.amount>0)require(s.nextDate>=s.trialEnd){"First regular charge must be on or after the trial ends"}}
        require(s.trialDaysBefore in 0..30&&(!s.trialReminder||s.trialEnd.isNotBlank()))
        require(s.priceHistory.size<=1000&&s.priceHistory.map{it.id}.distinct().size==s.priceHistory.size)
        s.priceHistory.forEachIndexed{i,p->require(p.id.isNotBlank()&&p.currency in budgetCurrencies&&p.cycle in subscriptionCycles&&p.amount in 0..99999999999L&&p.annualFee in 0..99999999999L);if(p.effective.isNotBlank())LocalDate.parse(p.effective)else require(i==0)}
        LocalDate.parse(s.nextDate)
        if(s.annualFee>0)LocalDate.parse(s.annualDate)
        if(s.account.isNotBlank())require(account(s.account).currency==s.currency){"Payment account must use the subscription currency"}
    }
}
fun BState.saveSubscription(s:BSubscription,today:LocalDate=LocalDate.now()):BState{
 val old=subscriptions.firstOrNull{it.id==s.id}
 fun snapshot(v:BSubscription,date:String)=BSubscriptionPrice(effective=date,amount=v.amount,currency=v.currency,cycle=v.cycle,annualFee=v.annualFee)
 val history=when{
  old==null->s.priceHistory.ifEmpty{listOf(snapshot(s,today.toString()))}
  old.amount!=s.amount||old.annualFee!=s.annualFee||old.cycle!=s.cycle||old.currency!=s.currency->old.priceHistory.ifEmpty{listOf(snapshot(old,""))}+snapshot(s,today.toString())
  else->old.priceHistory
 }
 val saved=s.copy(priceHistory=history)
 return copy(subscriptions=subscriptions.filterNot{it.id==s.id}+saved).validate()
}
