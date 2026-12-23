package com.jc.hub.data
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class CustomFinancePaymentTest{
 private val today=LocalDate.of(2026,12,22)
 private val p=BFinance(id="test",name="Synthetic plan",purchase=40000,total=40000,monthly=10000,months=4,firstDue="2026-12-01")
 private val s=BState(financing=listOf(p)).validate()
 @Test fun differentAmountsAdjustOnlyFinal(){
  val more=s.setCustomFinancePaid(p,0,15000,today)
  assertEquals(listOf(15000L,10000L,10000L,5000L),more.schedule().map{it.amount})
  val less=s.setCustomFinancePaid(p,0,7000,today)
  assertEquals(listOf(7000L,10000L,10000L,13000L),less.schedule().map{it.amount})
  val saved=s.copy(financing=listOf(more)).validate()
  assertEquals(15000L,saved.financePaid(more));assertEquals(0L,saved.financeOutstanding(more,more.schedule().first()));assertTrue(saved.transactions.isEmpty())
  assertEquals(0L,saved.monthRoom("2026-12","CAD",today).spending)
  assertEquals(saved,BudgetJson.decode(BudgetJson.encode(saved)))
  assertEquals(p,saved.markFinanceInstallmentPaid(p.id,0,false,today).financing.single())
 }
 @Test fun cumulativeAndBounded(){
  val first=s.setCustomFinancePaid(p,0,15000,today)
  val withFirst=s.copy(financing=listOf(first))
  val second=withFirst.setCustomFinancePaid(first,1,7000,today)
  assertEquals(listOf(15000L,7000L,10000L,8000L),second.schedule().map{it.amount})
  assertThrows(IllegalArgumentException::class.java){s.setCustomFinancePaid(p,0,25000,today)}
  assertEquals(0L,s.setCustomFinancePaid(p,0,20000,today).schedule().last().amount)
 }
}
