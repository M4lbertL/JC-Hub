package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*
import org.json.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class CalendarAndPricesTest{
 private val today=LocalDate.of(2026,12,13)
 private val bank=BAccount(id="cash",name="Chequing",opening=100000,openingDate="2026-01-01")
 private val card=BAccount(id="visa",name="Visa",type="credit",opening=10000,openingDate="2026-01-01")
 private val sub=BSubscription(id="gym",name="Fit4Less",amount=2000,nextDate="2026-12-15",annualFee=6000,annualDate="2026-12-20",trialEnd="2026-12-14",trialReminder=true,account=bank.id)
 private fun fixture():BState{
  val plan=BFinance(id="plan",name="Phone",purchase=30000,total=30000,monthly=10000,months=3,firstDue="2026-12-05",cycle="weekly",payments=listOf(BFinancePayment(id="p1",installment=0,date="2026-12-05",amount=10000,historical=true)))
  val statement=BStatement(id="statement",account=card.id,opened="2026-11-01",closed="2026-11-30",due="2026-12-21",previous=0,balance=10000,minimum=2500)
  return BState(accounts=listOf(bank,card),financing=listOf(plan),subscriptions=listOf(sub),bills=listOf(BBill(id="internet",name="Internet",account=bank.id,amount=8500,due="2026-12-18")),statements=listOf(statement),transactions=listOf(BTx(id="card-pay",account=bank.id,to=card.id,date="2026-12-10",description="Card payment",kind="payment",amount=2000))).validate()
 }
 @Test fun calendarCombinesAllSourcesAndAnnualTrialEntriesWithoutChangingLedger(){
  val state=fixture();val before=BudgetJson.encode(state)
  val events=state.paymentCalendar(today.withDayOfMonth(1),today.withDayOfMonth(31),"CAD",today)
  assertEquals(setOf("Financing","Subscriptions","Bills","Cards"),events.map{it.source}.toSet())
  assertEquals(events.size,events.map{it.id}.distinct().size)
  assertEquals("Paid",events.first{it.id=="finance:plan:0"}.status)
  assertEquals("Overdue",events.first{it.id=="finance:plan:1"}.status)
  assertEquals(8000L,events.single{it.source=="Cards"}.amount)
  assertTrue(events.single{it.source=="Cards"}.detail.contains("5.00"))
  assertEquals(6000L,events.single{it.detail=="Annual fee"}.amount)
  assertEquals(0L,events.single{it.detail.startsWith("Trial ends")}.amount)
  assertEquals(before,BudgetJson.encode(state));assertEquals(1,state.transactions.size)
 }
 @Test fun calendarCurrencyRangeAndPaidBillMatchingUseActualPostedPayments(){
  val state=fixture();assertTrue(state.paymentCalendar(today,today.plusDays(20),"USD",today).isEmpty())
  val pay=BTx(id="internet-payment",account=bank.id,date="2026-12-12",description="Internet",amount=8500)
  val matched=state.copy(transactions=state.transactions+pay,bills=state.bills.map{it.copy(matchedTx=pay.id)}).validate()
  assertEquals("Paid",matched.paymentCalendar(today,today.plusDays(10),"CAD",today).single{it.source=="Bills"}.status)
  assertEquals("Upcoming",matched.copy(transactions=matched.transactions.map{if(it.id==pay.id)it.copy(status="pending")else it}).paymentCalendar(today,today.plusDays(10),"CAD",today).single{it.source=="Bills"}.status)
  assertThrows(IllegalArgumentException::class.java){state.paymentCalendar(today,today.plusDays(367),"CAD",today)}
 }
 @Test fun simultaneousSubscriptionAnnualAndRegularChargesRemainDistinctForecasts(){
  val s=fixture().copy(subscriptions=listOf(sub.copy(nextDate="2026-12-20",trialEnd="")))
  val events=s.paymentCalendar(LocalDate.of(2026,12,20),LocalDate.of(2026,12,20),"CAD",today).filter{it.source=="Subscriptions"}
  assertEquals(2,events.size);assertEquals(setOf("Annual fee","Regular charge"),events.map{it.detail}.toSet());assertTrue(events.all{it.status=="Forecast"})
 }
 @Test fun priceChangesAreDatedAndNotesOrStatusChangesDoNotInventChanges(){
  val start=BState(accounts=listOf(bank)).saveSubscription(sub,today.minusMonths(1))
  val first=start.subscriptions.single();assertEquals(1,first.priceHistory.size)
  val changed=start.saveSubscription(first.copy(amount=2500,annualFee=7000),today)
  val saved=changed.subscriptions.single();assertEquals(2,saved.priceHistory.size);assertEquals(2000L,saved.priceHistory.first().amount);assertEquals(2500L,saved.priceHistory.last().amount);assertEquals(today.toString(),saved.priceHistory.last().effective)
  val paused=changed.saveSubscription(saved.copy(status="paused",notes="Call provider"),today)
  assertEquals(saved.priceHistory,paused.subscriptions.single().priceHistory);assertEquals(start.transactions,changed.transactions);assertEquals(start.balance(bank),changed.balance(bank))
 }
 @Test fun legacyPriceFirstChangeKeepsUnknownStartDateAndRecordsCurrencyAndCycle(){
  val s=BState(accounts=listOf(bank),subscriptions=listOf(sub.copy(trialEnd="",trialReminder=false)))
  val updated=s.saveSubscription(s.subscriptions.single().copy(account="",currency="USD",cycle="annual",annualFee=0),today).subscriptions.single()
  assertEquals("",updated.priceHistory.first().effective);assertEquals("CAD",updated.priceHistory.first().currency);assertEquals("USD",updated.priceHistory.last().currency);assertEquals("annual",updated.priceHistory.last().cycle)
 }
 @Test fun oldJsonGetsSafeDefaultsWithoutInventingPricesOrTrials(){
  val json=JSONObject(BudgetJson.encode(fixture()));json.getJSONObject("settings").remove("compactOverview")
  val s=json.getJSONArray("subscriptions").getJSONObject(0);listOf("trialEnd","trialReminder","trialDaysBefore","priceHistory").forEach{s.remove(it)}
  val state=BudgetJson.decode(json.toString());assertTrue(state.settings.compactOverview);assertTrue(state.subscriptions.single().priceHistory.isEmpty());assertEquals("",state.subscriptions.single().trialEnd);assertFalse(state.subscriptions.single().trialReminder)
 }
 @Test fun newStateRoundTripsThroughEncryptedAndSelectiveBackup(){
  val original=fixture().copy(settings=BSettings(compactOverview=false)).saveSubscription(sub.copy(amount=2500),today)
  val decoded=BudgetJson.decode(BudgetBackup.decrypt(BudgetBackup.encrypt(BudgetJson.encode(original),"test-password".toCharArray()),"test-password".toCharArray()))
  assertEquals(original,decoded)
  val restored=BudgetBackup.restore(original.copy(subscriptions=emptyList()),decoded,BackupSelection(),false);assertEquals(original,restored)
 }
 @Test fun trialNeedsAValidDateAndRegularChargesCannotPrecedeTrialEnd(){
  assertThrows(IllegalArgumentException::class.java){BState().saveSubscription(sub.copy(account="",nextDate="2026-12-10"),today)}
  assertThrows(java.time.format.DateTimeParseException::class.java){BState().saveSubscription(sub.copy(account="",trialEnd="bad-date"),today)}
  assertThrows(IllegalArgumentException::class.java){BState().saveSubscription(sub.copy(account="",trialEnd=""),today)}
  val free=sub.copy(account="",amount=0,annualFee=0);assertEquals(0L,BState().saveSubscription(free,today).subscriptions.single().annualEstimate())
 }
}
