package com.mohammedmustafa.almizan.bakery;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Parses decimal input from Arabic, Persian, and Western keyboards without changing its value. */
public final class LocalizedNumberParser {
    private LocalizedNumberParser() {}

    public static String normalize(String input) {
        if (input == null) throw new IllegalArgumentException("Number is required");
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                out.append((char) ('0' + c - '\u0660'));
            } else if (c >= '\u06F0' && c <= '\u06F9') {
                out.append((char) ('0' + c - '\u06F0'));
            } else if (c == '\u066B') {
                out.append('.');
            } else if (c == '\u066C' || c == ',' || Character.isWhitespace(c) || c == '\u00A0' || c == '\u202F') {
                // Arabic/Western grouping separators and visual spaces do not change the value.
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Parses a value with the requested number of fractional decimal places into integer minor units. */
    public static long parseScaled(String input, int scale) {
        if (scale < 0 || scale > 9) throw new IllegalArgumentException("Invalid decimal scale");
        String normalized = normalize(input);
        if (normalized.isEmpty()) throw new NumberFormatException("Number is empty");
        return new BigDecimal(normalized).movePointRight(scale)
            .setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    public static long parseWhole(String input) {
        return parseScaled(input, 0);
    }
}
