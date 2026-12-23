package com.evefarm.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TypedNumberTest {

    @Test
    void aDecimalMayHaveAPointOrAComma() {
        assertEquals(1.5, TypedNumber.decimal("1.5"));
        assertEquals(1.5, TypedNumber.decimal("1,5"));
        assertEquals(1.125, TypedNumber.decimal("1,125"));
        assertEquals(0.5, TypedNumber.decimal(" .5 % "));
        assertEquals(90, TypedNumber.decimal("90"));
        for (String wrong : List.of("", "%", "1,234.5", "1.2.3", "abc", "1.5x", "-", ".")) {
            assertNull(TypedNumber.decimal(wrong), wrong);
        }
    }

    @Test
    void separatorsInAWholeNumberOnlyGroupThousands() {
        assertEquals(10_000, TypedNumber.whole("10000"));
        assertEquals(10_000, TypedNumber.whole("10,000"));
        assertEquals(10_000, TypedNumber.whole("10.000"));
        assertEquals(2_500_000, TypedNumber.whole("2 500 000"));
        for (String wrong : List.of("", "1.5", "1,5", "10.00", "0,125", "1,000.000", "1,0000", "12a")) {
            assertNull(TypedNumber.whole(wrong), wrong);
        }
    }

    @Test
    void anAmountIsReadTheWayTheTablesShowItOrTheEuropeanWay() {
        assertEquals(1_234_567.89, TypedNumber.amount("1,234,567.89"));
        assertEquals(1_234_567.89, TypedNumber.amount("1.234.567,89"));
        assertEquals(1_000_000, TypedNumber.amount("1.000.000"));
        assertEquals(1_000, TypedNumber.amount("1,000"));
        assertEquals(1, TypedNumber.amount("1.000"));
        assertEquals(0.125, TypedNumber.amount("0,125"));
        assertEquals(-1.5, TypedNumber.amount("-1,5"));
        assertNull(TypedNumber.amount("1,23,456"));
        assertNull(TypedNumber.amount("Caldari Navy"));
    }

    @Test
    void anAmountMayEndInThousandsMillionsBillionsOrTrillions() {
        assertEquals(250_000, TypedNumber.amount("250k"));
        assertEquals(1_500_000_000, TypedNumber.amount("1.5b"));
        assertEquals(1_500_000_000, TypedNumber.amount("1,5 B ISK"));
        assertEquals(2_000_000_000_000.0, TypedNumber.amount("2T"));
        assertEquals(4_100_000, TypedNumber.amount("4.1m"));
        assertEquals(16_600_000, TypedNumber.amount("16,6m"));
        assertNull(TypedNumber.amount("9".repeat(400)));
        assertNull(TypedNumber.amount("b"));
        assertNull(TypedNumber.amount("ISK"));
    }
}
