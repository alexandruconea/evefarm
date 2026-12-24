package com.evefarm.ui;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

final class JumpText {

    private static final double ROUNDING = 1e-6;

    static String range(double lightYears) {
        return format("0.##", lightYears);
    }

    static String distance(double lightYears) {
        return format("#,##0.00", lightYears);
    }

    private static String format(String pattern, double lightYears) {
        return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.US)).format(lightYears) + " ly";
    }

    static String minutes(double minutes) {
        long whole = (long) Math.ceil(minutes - ROUNDING);
        String rest = whole % 60 == 0 && whole > 0 ? "" : whole % 60 + " min";
        return whole < 60 ? rest : (whole / 60 + " h " + rest).strip();
    }

    private JumpText() {
    }
}
