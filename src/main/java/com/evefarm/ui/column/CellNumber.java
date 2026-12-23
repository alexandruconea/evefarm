package com.evefarm.ui.column;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record CellNumber(double value, boolean time) {

    private static final String BLUEPRINT_COPY = "Copy, ";
    private static final Pattern AMOUNT = Pattern.compile("(?:" + BLUEPRINT_COPY + ")?([+-]?\\d[\\d,]*(?:\\.\\d+)?)"
            + "(?:%| m3| jumps| runs?| / [\\d,]+)?");
    private static final Pattern CLOCK = Pattern.compile("(?:(\\d+):)?(\\d+):(\\d{2})");
    private static final Pattern DURATION =
            Pattern.compile("(?:(\\d+)d)? ?(?:(\\d+)h)? ?(?:(\\d+)m)? ?(?:(\\d+)s)?");

    public static CellNumber of(Object cell) {
        if (cell instanceof Isk isk && isk.isEmpty()) {
            return null;
        }
        if (cell instanceof Number number) {
            return new CellNumber(number.doubleValue(), false);
        }
        String text = cell == null ? "" : cell.toString().strip();
        if (!startsLikeANumber(text)) {
            return null;
        }
        Matcher amount = AMOUNT.matcher(text);
        if (amount.matches()) {
            return new CellNumber(Double.parseDouble(amount.group(1).replace(",", "")), false);
        }
        Matcher clock = CLOCK.matcher(text);
        if (clock.matches()) {
            return time(null, clock.group(1), clock.group(2), clock.group(3));
        }
        Matcher duration = DURATION.matcher(text);
        return duration.matches()
                ? time(duration.group(1), duration.group(2), duration.group(3), duration.group(4)) : null;
    }

    private static boolean startsLikeANumber(String text) {
        char first = text.isEmpty() ? ' ' : text.charAt(0);
        return Character.isDigit(first) || first == '-' || first == '+' || text.startsWith(BLUEPRINT_COPY);
    }

    private static CellNumber time(String days, String hours, String minutes, String seconds) {
        return new CellNumber(part(days) * 86_400 + part(hours) * 3_600 + part(minutes) * 60 + part(seconds), true);
    }

    private static double part(String digits) {
        return digits == null ? 0 : Double.parseDouble(digits);
    }
}
