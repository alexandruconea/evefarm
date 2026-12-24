package com.evefarm.ui;

import java.util.Comparator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record StationName(String place, String title) {

    static final Comparator<StationName> BY_ORBIT = Comparator.comparingInt(StationName::orbit)
            .thenComparing(StationName::title);

    private static final String SEPARATOR = " - ";
    private static final Pattern PLANET = Pattern.compile("[IVX]+( \\(.*\\))?");
    private static final Pattern CELESTIAL = Pattern.compile("(?:Planet )?([IVX]+)\\b(?:.* - Moon (\\d+))?.*");
    private static final Map<Character, Integer> NUMERALS = Map.of('I', 1, 'V', 5, 'X', 10);
    private static final int MOST_MOONS = 1_000;

    static StationName of(String station, String system) {
        String rest = station.startsWith(system + " ") ? station.substring(system.length() + 1) : station;
        String name = rest.startsWith("- ") ? rest.substring(2) : rest;
        int end = name.lastIndexOf(SEPARATOR);
        if (end < 0) {
            return new StationName("", name);
        }
        String place = name.substring(0, end);
        return new StationName(PLANET.matcher(place).matches() ? "Planet " + place : place,
                name.substring(end + SEPARATOR.length()));
    }

    private int orbit() {
        Matcher celestial = CELESTIAL.matcher(place);
        if (!celestial.matches()) {
            return 0;
        }
        String moon = celestial.group(2);
        return MOST_MOONS * planet(celestial.group(1)) + (moon == null ? 0 : Integer.parseInt(moon));
    }

    private static int planet(String numeral) {
        int planet = 0;
        for (int i = 0; i < numeral.length(); i++) {
            int value = NUMERALS.get(numeral.charAt(i));
            boolean subtracted = i + 1 < numeral.length() && value < NUMERALS.get(numeral.charAt(i + 1));
            planet += subtracted ? -value : value;
        }
        return planet;
    }
}
