package com.mohammedmustafa.almizan.bakery;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocalizedNumberParserTest {
    @Test public void parsesArabicIndicAndPersianDigits() {
        assertEquals(1234500L, LocalizedNumberParser.parseScaled("١٬٢٣٤٫٥", 3));
        assertEquals(2500L, LocalizedNumberParser.parseScaled("۲٫۵", 3));
    }

    @Test public void parsesWesternGroupingAndDecimalSeparators() {
        assertEquals(1234500L, LocalizedNumberParser.parseScaled("1,234.5", 3));
        assertEquals(55000L, LocalizedNumberParser.parseWhole("55 000"));
    }

    @Test public void parsesWholeCurrencyAmountsWithoutRounding() {
        assertEquals(55000L, LocalizedNumberParser.parseWhole("٥٥٬٠٠٠"));
    }

    @Test(expected=ArithmeticException.class)
    public void rejectsExcessFractionalPrecision() {
        LocalizedNumberParser.parseScaled("1.2345", 3);
    }

    @Test(expected=ArithmeticException.class)
    public void rejectsOverflow() {
        LocalizedNumberParser.parseWhole("9223372036854775808");
    }

    @Test(expected=NumberFormatException.class)
    public void rejectsEmptyInput() {
        LocalizedNumberParser.parseWhole("  ");
    }
}
