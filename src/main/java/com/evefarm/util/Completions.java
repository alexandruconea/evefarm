package com.evefarm.util;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class Completions {

    private static final Comparator<String> SHORTEST = Comparator.comparingInt(String::length)
            .thenComparing(String.CASE_INSENSITIVE_ORDER);

    public static List<String> shortestFirst(Stream<String> names) {
        return names.distinct().sorted(SHORTEST).toList();
    }

    public static List<String> matching(String typed, Collection<String> names, int limit) {
        String wanted = typed.strip().toLowerCase(Locale.ROOT);
        return wanted.isEmpty() ? List.of() : names.stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(wanted))
                .sorted(Comparator.comparing((String name) -> !name.equalsIgnoreCase(wanted))
                        .thenComparing(name -> !name.toLowerCase(Locale.ROOT).startsWith(wanted)))
                .limit(limit)
                .toList();
    }

    public static String ofName(String typed, Iterable<String> names) {
        return first(typed, names, false);
    }

    public static String ofSearch(String typed, Iterable<String> names) {
        return first(typed, names, true);
    }

    private static String first(String typed, Iterable<String> names, boolean insideToo) {
        if (typed.isBlank()) {
            return null;
        }
        String start = null;
        String inside = null;
        for (String name : names) {
            if (name.equalsIgnoreCase(typed)) {
                return name;
            }
            if (start == null && startsWith(name, typed)) {
                start = name;
            }
            if (inside == null && insideToo) {
                inside = fromWord(name, typed);
            }
        }
        return start != null ? start : inside;
    }

    public static boolean startsWith(String name, String typed) {
        return name.regionMatches(true, 0, typed, 0, typed.length());
    }

    public static String fromWord(String name, String typed) {
        for (int i = 1; i < name.length() - typed.length(); i++) {
            if (!Character.isLetterOrDigit(name.charAt(i - 1))
                    && name.regionMatches(true, i, typed, 0, typed.length())) {
                return name.substring(i);
            }
        }
        return null;
    }

    public static String mostFrequent(Map<String, Integer> found) {
        return found.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey(SHORTEST.reversed())))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    private Completions() {
    }
}
