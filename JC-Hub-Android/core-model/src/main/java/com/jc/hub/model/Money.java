package com.jc.hub.model;
import java.math.*;
public final class Money {
    private Money() {}
    public static long parseMinor(String input) {
        if(!input.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException("Use a positive amount with at most two decimals");
        long result=new BigDecimal(input).movePointRight(2).longValueExact();
        if(result<=0) throw new IllegalArgumentException("Amount must be greater than zero");
        return result;
    }
    public static String format(long minor) { return BigDecimal.valueOf(minor,2).toPlainString(); }
}
