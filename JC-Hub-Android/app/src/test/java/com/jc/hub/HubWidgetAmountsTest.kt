package com.jc.hub
import com.jc.hub.data.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
class HubWidgetAmountsTest {
 private val today=LocalDate.of(2026,12,16)
 private val account=BAccount(id="cad",name="CAD")
 @Test fun spendingSeparatesRefundsPendingFutureTransfersAndCurrencies(){
  fun tx(id:String,kind:String="expense",amount:Long=1000,date:String="2026-12-15",status:String="posted",account:String="cad")=BTx(id=id,account=account,date=date,description=id,amount=amount,kind=kind,status=status)
  val state=BState(accounts=listOf(account,BAccount(id="usd",name="USD",currency="USD")),transactions=listOf(tx("expense"),tx("refund","refund",200),tx("pending",status="pending"),tx("future",date="2026-12-17"),tx("payment","payment"),tx("transfer","transfer"),tx("other-currency",account="usd"),tx("outside",date="2026-12-01")))
  assertEquals(800L,hubRecordedSpending(state,paymentWindow("week",today),"CAD",today=today))
  assertEquals(1800L,hubRecordedSpending(state,paymentWindow("month",today),"CAD",today=today))
 }
 @Test fun upcomingUsesUnpaidRemainderAndExcludesPausedSubscriptionsAndOtherCurrencies(){
  val plan=BFinance(id="loan",name="Laptop",purchase=2000,total=2000,monthly=1000,months=2,firstDue="2026-12-16",payments=listOf(BFinancePayment(installment=0,date="2026-12-16",amount=400,historical=true)))
  val state=BState(accounts=listOf(account),financing=listOf(plan),subscriptions=listOf(BSubscription(name="Music",amount=500,nextDate="2026-12-20"),BSubscription(name="Paused",amount=700,nextDate="2026-12-20",status="paused"),BSubscription(name="USD",currency="USD",amount=900,nextDate="2026-12-20")))
  val rows=hubUpcomingPayments(state,"CAD",today)
  assertEquals(1100L,rows.sumOf{it.amount});assertTrue(rows.all{it.currency=="CAD"});assertEquals(600L,rows.first{it.source=="Financing"}.amount)
 }
 @Test fun quickAccessPresetDoesNotReplaceSavedLayouts(){
  val preset=newPreset("Quick Access")
  assertEquals(listOf("budget_week","budget_month","budget_upcoming","vault_frequent"),preset.widgets.map{it.type})
 }
}
