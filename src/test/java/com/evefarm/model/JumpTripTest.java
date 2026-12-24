package com.evefarm.model;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static com.evefarm.model.JumpShipFixture.RHEA;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpTripTest {

    private static JumpTrip trip(JumpSkills skills, List<Double> lightYears, double fatigueBefore) {
        return JumpTrip.of(new JumpDrive(RHEA, skills, Economizers.NONE), lightYears, fatigueBefore);
    }

    @Test
    void aTripAddsUpItsJumpsAndTheWaitsBetweenThem() {
        JumpTrip trip = trip(JumpSkills.ALL_AT_FIVE, List.of(10.0, 10.0, 6.0), 0);

        assertEquals(26, trip.lightYears());
        assertEquals(65_000, trip.fuel());
        assertEquals(4, trip.waiting());
        assertEquals(54.4, trip.fatigue(), 1e-9);
    }

    @Test
    void theShipRefuelsWhenTheNextJumpNeedsMoreThanWhatIsLeft() {
        JumpTrip trip = trip(new JumpSkills(5, 0, 0), Collections.nCopies(9, 10.0), 0);

        assertEquals(List.of(4, 8), IntStream.range(0, 9).filter(i -> trip.jumps().get(i).refuelFirst()).boxed()
                .toList());
    }

    @Test
    void theFatigueYouStartWithMakesTheFirstWaitLonger() {
        assertEquals(new JumpRest(12, 240), trip(JumpSkills.ALL_AT_FIVE, List.of(10.0), 120).jumps().getFirst()
                .rest());
    }

    @Test
    void noWaitIsLongerThanHalfAnHourAndNoFatigueThanFiveHours() {
        assertEquals(List.of(new JumpRest(8, 80), new JumpRest(8, 300)),
                JumpRest.after(List.of(7.0, 7.0), 1, 0));
        assertEquals(List.of(new JumpRest(30, 300), new JumpRest(27, 300)),
                JumpRest.after(List.of(7.0, 7.0), 1, 300));
    }

    @Test
    void noJumpTakesNothing() {
        assertEquals(0, JumpTrip.NONE.fuel());
        assertEquals(0, JumpTrip.NONE.waiting());
        assertEquals(0, JumpTrip.NONE.fatigue());
    }
}
