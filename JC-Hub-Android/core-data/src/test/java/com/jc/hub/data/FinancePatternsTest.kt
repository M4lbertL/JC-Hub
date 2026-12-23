package com.jc.hub.data

import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class FinancePatternsTest {
 private val first=LocalDate.of(2026,12,13)
 private val last=LocalDate.of(2027,3,28)
 private fun plan()=BFinance(id="p",name="Samsung",purchase=342461,total=342461,monthly=21404,months=16,firstDue=first.toString(),cycle="weekly",finalDue=last.toString(),exactTerm=true)
 @Test fun screenshotRemainderKeepsSixteenPaymentsAndExactLenderTotal(){
  val p=plan();val ds=p.schedule()
  assertEquals(16,ds.size);assertTrue(ds.dropLast(1).all{it.amount==21404L})
  assertEquals(21401L,ds.last().amount);assertEquals(342461L,ds.sumOf{it.amount});assertEquals(last.toString(),ds.last().date)
  BState(financing=listOf(p)).validate()
 }
 @Test fun largerFinalRemainderIsAllowedInsteadOfBlockingSave(){
  val p=plan().copy(total=342467)
  assertEquals(21407L,p.schedule().last().amount);BState(financing=listOf(p)).validate()
 }
 @Test fun patternsUseExactDatesAndAmountsWithWeeklyRankedBeforeUnalignedMonthly(){
  val patterns=financePatterns(342461,first,last)
  assertEquals("weekly",patterns.first().cycle)
  val w=patterns.single{it.cycle=="weekly"};assertEquals(16,w.count);assertEquals(21404L,w.regular);assertEquals(21401L,w.final);assertTrue(w.aligned)
  assertTrue(patterns.any{it.cycle=="monthly"})
  patterns.forEach{a->val ds=plan().copy(total=342461,monthly=a.regular,months=a.count,cycle=a.cycle).schedule();assertEquals(last.toString(),ds.last().date);assertEquals(342461L,ds.sumOf{it.amount});assertTrue(ds.all{it.amount>0})}
 }
 @Test fun monthEndLeapAnchorsAndShortFinalPeriodKeepExplicitFinalDate(){
  val f=LocalDate.of(2028,1,31);val l=LocalDate.of(2028,4,15)
  val a=financePatterns(10000,f,l).single{it.cycle=="monthly"}
  assertEquals(4,a.count);assertFalse(a.aligned)
  val ds=plan().copy(total=10000,monthly=a.regular,months=a.count,firstDue=f.toString(),finalDue=l.toString(),cycle=a.cycle).schedule()
  assertEquals(listOf("2028-01-31","2028-02-29","2028-03-31","2028-04-15"),ds.map{it.date})
 }
 @Test fun tinyAmountsAndLongTermsNeverCreateZeroPaymentsOrExceedLimit(){
  val patterns=financePatterns(3,first,last)
  assertTrue(patterns.all{it.count<=3&&it.regular>0&&it.final>0})
  assertTrue(financePatterns(100000,first,first.plusYears(60)).all{it.count<=600})
  val one=financePatterns(1,first,first).first();assertEquals(1,one.count);assertEquals(1L,one.final)
 }
 @Test fun invalidRangesAndOverpaidScheduledRemaindersAreRejectedClearly(){
  assertThrows(IllegalArgumentException::class.java){financePatterns(100,first,first.minusDays(1))}
  assertThrows(IllegalArgumentException::class.java){financePatterns(0,first,last)}
  val error=assertThrows(IllegalArgumentException::class.java){plan().copy(total=100).schedule()}
  assertTrue(error.message!!.contains("Earlier installments"))
  assertThrows(IllegalArgumentException::class.java){plan().copy(finalDue=first.toString()).schedule()}
 }
 @Test fun legacyJsonPreservesShorterMaximumTermWithoutMigratingHistory(){
  val p=plan().copy(total=10000,purchase=10000,monthly=5000,months=12,finalDue="",exactTerm=false)
  val json=JSONObject(BudgetJson.encode(BState(financing=listOf(p))))
  val record=json.getJSONArray("financing").getJSONObject(0);record.remove("exactTerm");record.remove("finalDue")
  val restored=BudgetJson.decode(json.toString()).financing.single()
  assertEquals(p,restored);assertEquals(2,restored.schedule().size)
 }
 @Test fun explicitDateAndExactTermRoundTripThroughEncryptedBackup(){
  val state=BState(financing=listOf(plan())).validate()
  val bytes=BudgetBackup.encrypt(BudgetJson.encode(state),"test-password".toCharArray())
  val decoded=BudgetJson.decode(BudgetBackup.decrypt(bytes,"test-password".toCharArray()))
  assertEquals(state,decoded);assertEquals(state,BudgetBackup.restore(state.copy(financing=emptyList()),decoded,BackupSelection(),false))
 }
 @Test fun fifteenHistoricalPaymentsLeaveOnlyExactFinalAndDoNotCreateExpenses(){
  var s=BState(financing=listOf(plan())).validate()
  repeat(15){s=s.markFinanceInstallmentPaid("p",it,true,last)}
  val p=s.financing.single();assertEquals(321060L,s.financePaid(p));assertEquals(21401L,s.financeOutstanding(p,p.schedule().last(),last.toString()))
  assertTrue(s.transactions.isEmpty());assertEquals(0L,s.cashFlow(first,last,"CAD").expenses)
  val incompatible=p.copy(total=321061,monthly=20000)
  assertThrows(IllegalArgumentException::class.java){s.copy(financing=listOf(incompatible)).validate()}
  assertEquals(15,p.payments.size);assertTrue(p.payments.all{it.amount==21404L})
 }
}
