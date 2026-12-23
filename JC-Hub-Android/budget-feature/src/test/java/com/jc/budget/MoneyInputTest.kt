package com.jc.budget

import org.junit.Assert.*
import org.junit.Test

class MoneyInputTest {
    @Test fun wholeAndPartialDecimalsArePaddedWithoutChangingValue(){
        val cases=mapOf("20" to "20.00","20.5" to "20.50","20.50" to "20.50","20." to "20.00",
            ".5" to "0.50","0" to "0.00","0.01" to "0.01","-20.5" to "-20.50",
            "1,234.5" to "1234.50"," 20.50 " to "20.50","" to "")
        cases.forEach{(entered,expected)->assertEquals(entered,expected,normalizedMoneyInput(entered))}
        assertEquals(2000L,inputAmount("20"))
        assertEquals(2050L,inputAmount("20.5"))
        assertEquals(2050L,inputAmount("20.50"))
        assertEquals(50L,inputAmount(".5"))
        assertEquals(0L,inputAmount("0",true))
    }
    @Test fun invalidPrecisionAndPunctuationNeverRoundOrBecomeAnotherAmount(){
        listOf("20.501","20.50.00","20,50","1,23.45","2e3","NaN","--20").forEach{
            assertNull(it,normalizedMoneyInput(it))
            assertThrows(IllegalArgumentException::class.java){inputAmount(it)}
        }
        assertThrows(IllegalArgumentException::class.java){inputAmount("")}
        assertThrows(IllegalArgumentException::class.java){inputAmount("-20")}
        assertThrows(IllegalArgumentException::class.java){inputAmount("0")}
    }
}
