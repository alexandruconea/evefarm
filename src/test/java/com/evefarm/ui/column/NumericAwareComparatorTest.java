package com.evefarm.ui.column;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumericAwareComparatorTest {

    private static List<String> sorted(String... values) {
        List<String> list = new ArrayList<>(List.of(values));
        list.sort(NumericAwareComparator.INSTANCE);
        return list;
    }

    @Test
    void amountsWithThousandsSeparatorsSortByValue() {
        assertEquals(List.of("950.00", "1,200.50", "12,000,000.00"),
                sorted("12,000,000.00", "950.00", "1,200.50"));
    }

    @Test
    void trainingAndJobTimesSortByLength() {
        assertEquals(List.of("45s", "1m 41s", "1h 41m", "5d 10h 4m", "21d 5h 2m"),
                sorted("21d 5h 2m", "1h 41m", "5d 10h 4m", "45s", "1m 41s"));
    }

    @Test
    void runTimesSortByLength() {
        assertEquals(List.of("09:59", "12:34", "1:02:03"), sorted("1:02:03", "09:59", "12:34"));
    }

    @Test
    void orderQuantitiesSortByWhatIsLeft() {
        assertEquals(List.of("5 / 10", "10 / 10", "1,500 / 2,000"), sorted("10 / 10", "1,500 / 2,000", "5 / 10"));
    }

    @Test
    void gainsWithAPlusSignSortByValue() {
        assertEquals(List.of("-1,000", "-500", "+12", "+900", "+1,234"),
                sorted("+1,234", "+900", "+12", "-500", "-1,000"));
    }

    @Test
    void blueprintCopiesSortByTheirRuns() {
        assertEquals(List.of("Copy, 1 run", "Copy, 5 runs", "Copy, 1,200 runs", "Copy, price not counted", "Original"),
                sorted("Original", "Copy, 1,200 runs", "Copy, price not counted", "Copy, 5 runs", "Copy, 1 run"));
    }

    @Test
    void emptyCellsComeFirstThenNumbersThenWords() {
        assertEquals(List.of("", "3", "100", "20 ships", "No sales"),
                sorted("20 ships", "3", "No sales", "", "100"));
    }

    @Test
    void aColumnThatMixesNumbersAndWordsAlwaysSortsTheSameWay() {
        List<String> cells = List.of("", "5", "-3", "12%", "1,200", "20 ships", "100MN Afterburner I", "1h 5m",
                "12:34", "7 / 10", "3 jumps", "1.50 m3", "No sales", "2026-11-28 10:00", "J123456", "0.5");
        List<String> expected = sorted(cells.toArray(String[]::new));
        Random random = new Random(7);
        for (int run = 0; run < 200; run++) {
            List<String> many = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                many.addAll(cells);
            }
            Collections.shuffle(many, random);
            many.sort(NumericAwareComparator.INSTANCE);
            assertEquals(expected, many.stream().distinct().toList());
        }
    }

    @Test
    void wordsStillSortAlphabetically() {
        assertEquals(List.of("Caldari Navy", "No sales", "T3 Fierce"), sorted("T3 Fierce", "No sales", "Caldari Navy"));
    }
}
