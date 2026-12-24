package com.evefarm.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpTextTest {

    @ParameterizedTest
    @CsvSource({"0, 0 min", "1.737, 2 min", "2.0000001, 2 min", "59.2, 1 h", "60, 1 h", "61, 1 h 1 min",
            "300, 5 h"})
    void minutesAreRoundedUpLikeTheTimersInEve(double minutes, String text) {
        assertEquals(text, JumpText.minutes(minutes));
    }

    @Test
    void lightYearsAreWrittenShortForARangeAndInFullForAJump() {
        assertEquals("10 ly", JumpText.range(10));
        assertEquals("7.5 ly", JumpText.range(7.5));
        assertEquals("6.3 ly", JumpText.range(3.5 * 1.8));
        assertEquals("8.69 ly", JumpText.distance(8.68683));
        assertEquals("1,234.50 ly", JumpText.distance(1_234.5));
    }
}
