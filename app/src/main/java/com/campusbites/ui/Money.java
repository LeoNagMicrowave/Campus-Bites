package com.campusbites.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class Money {
    private Money() {}
    public static String format(long centavos) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-PH")).format(BigDecimal.valueOf(centavos, 2));
    }
    public static long parse(String input) {
        try { return new BigDecimal(input.trim()).movePointRight(2).longValueExact(); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Enter a valid price with at most two decimal places."); }
    }
}
