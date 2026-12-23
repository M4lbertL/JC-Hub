package com.jc.budget

import java.math.BigDecimal
import java.math.RoundingMode

/** Pads cents without rounding or interpreting punctuation as a different amount. */
internal fun normalizedMoneyInput(text:String):String? {
    val trimmed=text.trim()
    if(trimmed.isEmpty())return ""
    // Period is the decimal separator; commas are optional thousands separators.
    if(!trimmed.matches(Regex("""-?\$?(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\.[0-9]{0,2})?|-?\$?\.[0-9]{1,2}""")))return null
    val value=trimmed.replace("$","").replace(",","")
    return runCatching{BigDecimal(value).setScale(2,RoundingMode.UNNECESSARY).toPlainString()}.getOrNull()
}

internal fun inputAmount(text:String,allowZero:Boolean=false):Long {
    val normalized=requireNotNull(normalizedMoneyInput(text)){"Use a decimal point and up to two decimal places"}
    return com.jc.hub.data.bamount(normalized,allowZero)
}
