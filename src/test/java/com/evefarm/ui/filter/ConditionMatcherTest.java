package com.evefarm.ui.filter;

import com.evefarm.model.AbyssFleet;
import com.evefarm.model.AbyssTier;
import com.evefarm.ui.column.Isk;
import org.junit.jupiter.api.Test;

import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.RowFilter;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConditionMatcherTest {

    private static final List<String> COLUMNS = List.of("Character", "Amount");

    private static RowFilter.Entry<Object, Integer> row(Object... values) {
        return new RowFilter.Entry<>() {
            @Override
            public Object getModel() {
                return null;
            }

            @Override
            public int getValueCount() {
                return values.length;
            }

            @Override
            public Object getValue(int index) {
                return values[index];
            }

            @Override
            public Integer getIdentifier() {
                return 0;
            }
        };
    }

    private static FilterCondition condition(String column, FilterCondition.Operator operator, String value) {
        FilterCondition condition = new FilterCondition();
        condition.setColumn(column);
        condition.setOperator(operator);
        condition.setValue(value);
        return condition;
    }

    private static boolean matches(RowFilter.Entry<Object, Integer> row, FilterCondition condition,
                                   List<String> columns) {
        return new ConditionMatcher(condition, columns).matches(row);
    }

    @Test
    void notEqualsIsTheOppositeOfEqualsAlsoForNumbers() {
        RowFilter.Entry<Object, Integer> row = row("Malpais Legate", 100.0);

        assertTrue(matches(row, condition("Amount", FilterCondition.Operator.EQUALS, "100"), COLUMNS));
        assertFalse(matches(row,
                condition("Amount", FilterCondition.Operator.NOT_EQUALS, "100"), COLUMNS));
        assertTrue(matches(row,
                condition("Amount", FilterCondition.Operator.NOT_EQUALS, "250"), COLUMNS));
    }

    @Test
    void notEqualsOnAllColumnsLeavesOutRowsWhereAnyColumnEqualsTheValue() {
        RowFilter.Entry<Object, Integer> row = row("Malpais Legate", 100.0);

        assertFalse(matches(row, condition(FilterCondition.ALL_COLUMNS,
                FilterCondition.Operator.NOT_EQUALS, "malpais legate"), COLUMNS));
        assertTrue(matches(row, condition(FilterCondition.ALL_COLUMNS,
                FilterCondition.Operator.NOT_EQUALS, "Sabina Preda"), COLUMNS));
    }

    @Test
    void otherConditionsOnAllColumnsMatchWhenAnyColumnMatches() {
        RowFilter.Entry<Object, Integer> row = row("Malpais Legate", 100.0);

        assertTrue(matches(row, condition(FilterCondition.ALL_COLUMNS,
                FilterCondition.Operator.CONTAINS, "legate"), COLUMNS));
        assertFalse(matches(row, condition(FilterCondition.ALL_COLUMNS,
                FilterCondition.Operator.CONTAINS, "preda"), COLUMNS));
    }

    @Test
    void theSearchLooksInEveryColumnWithoutCaringForCase() {
        RowFilter.Entry<Object, Integer> row = row("Malpais Legate", Isk.of(26_378_176.31));

        assertTrue(matches(row, FilterBarPanel.search("  LEGATE "), COLUMNS));
        assertTrue(matches(row, FilterBarPanel.search("26,378,176"), COLUMNS));
        assertFalse(matches(row, FilterBarPanel.search("Barset"), COLUMNS));
    }

    @Test
    void iconsAndEmptyCellsAreNotFoundAsText() {
        RowFilter.Entry<Object, Integer> row = row(new ImageIcon(new byte[0]), null);

        for (String text : List.of("con", "ima", "javax", "null", "@")) {
            assertFalse(matches(row, FilterBarPanel.search(text), COLUMNS), text);
        }
        assertFalse(matches(row, condition(FilterCondition.ALL_COLUMNS,
                FilterCondition.Operator.GREATER_THAN, "0"), COLUMNS), "an icon has no number");
    }

    private static boolean matches(Object cell, FilterCondition.Operator operator, String value) {
        return matches(row("Malpais Legate", cell), condition("Amount", operator, value), COLUMNS);
    }

    @Test
    void namesWithDigitsAreComparedAsNamesNotByTheirDigits() {
        assertFalse(matches("100MN Microwarpdrive II", FilterCondition.Operator.EQUALS, "100MN Afterburner I"));
        assertTrue(matches("100MN Microwarpdrive II", FilterCondition.Operator.NOT_EQUALS, "100MN Afterburner I"));
        assertTrue(matches("100MN Microwarpdrive II", FilterCondition.Operator.EQUALS, "100mn microwarpdrive ii"));
        assertFalse(matches("20 ships", FilterCondition.Operator.EQUALS, "20"));
        assertFalse(matches("20 ships", FilterCondition.Operator.GREATER_THAN, "5"), "a title isn't an amount");
    }

    @Test
    void amountsMayBeTypedWithAUnitOrInMillionsAndBillions() {
        assertFalse(matches(Isk.of(2_000_000.0), FilterCondition.Operator.GREATER_THAN, "1.5b"));
        assertTrue(matches(Isk.of(2_000_000_000.0), FilterCondition.Operator.GREATER_THAN, "1.5b"));
        assertTrue(matches(Isk.of(2_000_000.0), FilterCondition.Operator.GREATER_THAN, "1,999,999.99 ISK"));
        assertTrue(matches("1,500", FilterCondition.Operator.EQUALS, "1500"));
        assertTrue(matches("12.5%", FilterCondition.Operator.GREATER_THAN, "10%"));
        assertTrue(matches("1.50 m3", FilterCondition.Operator.LESS_THAN, "2 m3"));
        assertTrue(matches("5 / 10", FilterCondition.Operator.LESS_THAN, "6"), "5 of the 10 are left");
    }

    @Test
    void anyUnitMayFollowANumberTypedForAColumnOfNumbers() {
        assertTrue(matches("1,250.00", FilterCondition.Operator.GREATER_THAN, "1000 ISK/LP"));
        assertTrue(matches("1,250.00", FilterCondition.Operator.GREATER_THAN, "1,2k isk/lp"));
        assertTrue(matches(50, FilterCondition.Operator.GREATER_THAN, "20 runs"));
        assertTrue(matches(1_000L, FilterCondition.Operator.EQUALS, "1 000 pieces"));
        assertTrue(matches("5.0", FilterCondition.Operator.GREATER_THAN, "2 days"));
        assertTrue(matches(4, FilterCondition.Operator.EQUALS, "L4"));
        assertTrue(matches("5 / 10", FilterCondition.Operator.EQUALS, "5 / 10"));
        assertFalse(matches("5 / 20", FilterCondition.Operator.EQUALS, "5 / 10"));
        assertFalse(matches(5, FilterCondition.Operator.GREATER_THAN, "many"));
        assertFalse(matches(5, FilterCondition.Operator.LESS_THAN, "many"));
    }

    @Test
    void amountsTypedInMillionsAreExact() {
        for (int tenths = 1; tenths <= 5_000; tenths++) {
            Isk cell = Isk.of(tenths * 100_000.0);
            String typed = tenths / 10 + "." + tenths % 10 + "m";
            assertTrue(matches(cell, FilterCondition.Operator.EQUALS, typed), typed);
            assertFalse(matches(cell, FilterCondition.Operator.GREATER_THAN, typed), typed);
            assertFalse(matches(cell, FilterCondition.Operator.LESS_THAN, typed), typed);
        }
    }

    @Test
    void securityRoundedToMinusZeroIsZero() {
        List<String> columns = List.of("System", "Security");
        RowFilter.Entry<Object, Integer> row = row("1DQ1-A", "-0.0");

        assertTrue(matches(row, condition("Security", FilterCondition.Operator.EQUALS, "0"), columns));
        assertFalse(matches(row, condition("Security", FilterCondition.Operator.NOT_EQUALS, "0.0"), columns));
        assertFalse(matches(row, condition("Security", FilterCondition.Operator.LESS_THAN, "0"), columns));
        assertTrue(matches(row, condition("Security", FilterCondition.Operator.GREATER_THAN, "-0.1"), columns));
    }

    @Test
    void aSearchForANameInAllColumnsDoesNotFindItsDigitsAsAnAmount() {
        RowFilter.Entry<Object, Integer> row = row("Malpais Legate", 100L);

        assertFalse(matches(row, condition(FilterCondition.ALL_COLUMNS, FilterCondition.Operator.EQUALS,
                "100MN Afterburner I"), COLUMNS));
        assertTrue(matches(row, condition(FilterCondition.ALL_COLUMNS, FilterCondition.Operator.EQUALS,
                "100 units"), COLUMNS));
    }

    @Test
    void abyssTiersAndFleetsAreComparedByTheirNumber() {
        for (AbyssTier tier : AbyssTier.values()) {
            String cell = tier.toString();
            for (String typed : List.of("3", "T3", "T3 Fierce")) {
                assertEquals(tier.level() > 3, matches(cell, FilterCondition.Operator.GREATER_THAN, typed), cell);
                assertEquals(tier.level() < 3, matches(cell, FilterCondition.Operator.LESS_THAN, typed), cell);
                assertEquals(tier.level() == 3, matches(cell, FilterCondition.Operator.EQUALS, typed), cell);
            }
        }
        for (AbyssFleet fleet : AbyssFleet.values()) {
            assertEquals(AbyssFleet.shipsOf(fleet) > 1,
                    matches(fleet.toString(), FilterCondition.Operator.GREATER_THAN, "1"), fleet.toString());
        }
    }

    @Test
    void blueprintCopiesAreComparedByTheirRuns() {
        assertTrue(matches("Copy, 1,200 runs", FilterCondition.Operator.GREATER_THAN, "5"));
        assertTrue(matches("Copy, 1 run", FilterCondition.Operator.LESS_THAN, "5 runs"));
        assertFalse(matches("Copy, price not counted", FilterCondition.Operator.GREATER_THAN, "5"));
        assertFalse(matches("Original", FilterCondition.Operator.GREATER_THAN, "5"));
        assertTrue(matches("Original", FilterCondition.Operator.EQUALS, "original"));
    }

    @Test
    void timesMayBeTypedInWords() {
        assertTrue(matches("5h 10m", FilterCondition.Operator.GREATER_THAN, "2 h"));
        assertTrue(matches("5h 10m", FilterCondition.Operator.GREATER_THAN, "30 min"));
        assertTrue(matches("5h 10m", FilterCondition.Operator.LESS_THAN, "2 days"));
        assertTrue(matches("1h 30m", FilterCondition.Operator.EQUALS, "1.5h"));
        assertTrue(matches("1h 30m", FilterCondition.Operator.EQUALS, "1,5 hours"));
        assertTrue(matches("1h 30m", FilterCondition.Operator.EQUALS, "1 hour 30 minutes"));
        assertTrue(matches("14:30", FilterCondition.Operator.LESS_THAN, "15 Min"));
        assertTrue(matches("1h 5m", FilterCondition.Operator.EQUALS, "1h5min"));
        assertTrue(matches("45s", FilterCondition.Operator.GREATER_THAN, "20 seconds"));
        for (String notATime : List.of("2 h or so", "20 ships", "2 Destroyers", "100MN", "many")) {
            assertFalse(matches("5h 10m", FilterCondition.Operator.GREATER_THAN, notATime), notATime);
            assertFalse(matches("5h 10m", FilterCondition.Operator.LESS_THAN, notATime), notATime);
        }
    }

    @Test
    void durationsAreComparedByTheirLength() {
        assertFalse(matches("5m 10s", FilterCondition.Operator.GREATER_THAN, "1h"));
        assertTrue(matches("1h 5m", FilterCondition.Operator.GREATER_THAN, "1h"));
        assertTrue(matches("5d 10h 4m", FilterCondition.Operator.GREATER_THAN, "90"), "a plain number is in minutes");
        assertTrue(matches("12:34", FilterCondition.Operator.LESS_THAN, "15:00"));
        assertTrue(matches("1:02:00", FilterCondition.Operator.EQUALS, "1h 2m"));
    }

    @Test
    void wordsAndEmptyCellsAreNeitherMoreNorLessThanAnAmount() {
        for (Object cell : Arrays.asList("No sales", "", null, Isk.NONE)) {
            assertFalse(matches(cell, FilterCondition.Operator.GREATER_THAN, "5"), String.valueOf(cell));
            assertFalse(matches(cell, FilterCondition.Operator.LESS_THAN, "5"), String.valueOf(cell));
            assertFalse(matches(cell, FilterCondition.Operator.EQUALS, "5"), String.valueOf(cell));
        }
    }

    @Test
    void datesAndNamesAreComparedAsTheyAreWritten() {
        assertTrue(matches("2026-11-28 10:00", FilterCondition.Operator.GREATER_THAN, "2026-11-01"));
        assertTrue(matches("2026-11-28 10:00", FilterCondition.Operator.GREATER_THAN, "2026"));
        assertTrue(matches("2026-11-28 10:00", FilterCondition.Operator.LESS_THAN, "2026-12"));
        assertTrue(matches("Caldari Navy", FilterCondition.Operator.LESS_THAN, "Minmatar"));
    }

    @Test
    void theSearchAndTheFiltersStartEmpty() {
        assertNull(new FilterBarPanel("journal", COLUMNS, new JTable(), null, null).buildRowFilter());
    }
}
