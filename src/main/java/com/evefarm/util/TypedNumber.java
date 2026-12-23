package com.evefarm.util;

import java.util.Locale;
import java.util.regex.Pattern;

public final class TypedNumber {

    private static final Pattern SPACES = Pattern.compile("[\\s\\u00a0\\u202f]");
    private static final String GROUPED = "[1-9]\\d{0,2}(?:,\\d{3})+";
    private static final Pattern WHOLE = Pattern.compile("[+-]?(?:\\d+|" + GROUPED + ")");
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:\\d+\\.?\\d*|\\.\\d+)");
    private static final Pattern AMOUNT =
            Pattern.compile("[+-]?(?:(?:\\d+|" + GROUPED + ")(?:\\.\\d*)?|\\.\\d+)");

    public static Double whole(String text) {
        return readEitherWay(compact(text), WHOLE, 0);
    }

    public static Double decimal(String text) {
        String typed = compact(text).replace(',', '.');
        return read(typed.endsWith("%") ? typed.substring(0, typed.length() - 1) : typed, DECIMAL, 0);
    }

    public static Double amount(String text) {
        String typed = compact(text).toLowerCase(Locale.ROOT).replace("isk", "");
        int zeros = typed.isEmpty() ? 0 : switch (typed.charAt(typed.length() - 1)) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            case 't' -> 12;
            default -> 0;
        };
        return readEitherWay(zeros == 0 ? typed : typed.substring(0, typed.length() - 1), AMOUNT, zeros);
    }

    private static Double readEitherWay(String typed, Pattern pattern, int zeros) {
        Double number = read(typed, pattern, zeros);
        return number != null ? number
                : read(typed.replace(',', ' ').replace('.', ',').replace(' ', '.'), pattern, zeros);
    }

    private static Double read(String typed, Pattern pattern, int zeros) {
        if (!pattern.matcher(typed).matches()) {
            return null;
        }
        double number = Double.parseDouble(typed.replace(",", "") + "e" + zeros);
        return Double.isFinite(number) ? number : null;
    }

    private static String compact(String text) {
        return SPACES.matcher(text).replaceAll("");
    }

    private TypedNumber() {
    }
}
