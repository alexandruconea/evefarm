package com.evefarm.model;

import com.evefarm.model.Economizers.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.PANTHER;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JumpDriveTest {

    private static JumpDrive drive(JumpShip ship, JumpSkills skills) {
        return new JumpDrive(ship, skills, Economizers.NONE);
    }

    private static long fuelForTenLightYears(JumpShip ship, Economizers economizers) {
        return new JumpDrive(ship, JumpSkills.ALL_AT_FIVE, economizers).fuel(10);
    }

    @Test
    void eachLevelOfJumpDriveCalibrationAddsAFifthOfTheRange() {
        assertEquals(5, drive(RHEA, new JumpSkills(0, 5, 5)).range());
        assertEquals(9, drive(RHEA, new JumpSkills(4, 0, 0)).range());
        assertEquals(10, drive(RHEA, JumpSkills.ALL_AT_FIVE).range());
        assertEquals(7, drive(ARCHON, JumpSkills.ALL_AT_FIVE).range());
    }

    @Test
    void theFuelFallsWithJumpFuelConservationAndForAJumpFreighterAlsoWithItsOwnSkill() {
        assertEquals(100_000, drive(RHEA, new JumpSkills(5, 0, 0)).fuel(10));
        assertEquals(50_000, drive(RHEA, new JumpSkills(5, 5, 0)).fuel(10));
        assertEquals(25_000, drive(RHEA, JumpSkills.ALL_AT_FIVE).fuel(10));
        assertEquals(25_200, drive(RHEA, new JumpSkills(5, 4, 3)).fuel(6));
        assertEquals(15_000, drive(ARCHON, JumpSkills.ALL_AT_FIVE).fuel(10));
        assertEquals(21_718, drive(RHEA, JumpSkills.ALL_AT_FIVE).fuel(8.68683));
    }

    @Test
    void everyMoreEconomizerSavesLessThanTheOneBefore() {
        assertEquals(22_500, fuelForTenLightYears(RHEA, new Economizers(1, Kind.PROTOTYPE)));
        assertEquals(20_545, fuelForTenLightYears(RHEA, new Economizers(2, Kind.PROTOTYPE)));
        assertEquals(19_373, fuelForTenLightYears(RHEA, new Economizers(3, Kind.PROTOTYPE)));
        assertEquals(24_000, fuelForTenLightYears(RHEA, new Economizers(1, Kind.LIMITED)));
        assertEquals(23_250, fuelForTenLightYears(RHEA, new Economizers(1, Kind.EXPERIMENTAL)));
    }

    @Test
    void noEconomizersSaveNothingWhateverTheirNumber() {
        assertEquals(Economizers.NONE, new Economizers(2, Kind.NONE));
        assertEquals(25_000, fuelForTenLightYears(RHEA, new Economizers(2, Kind.NONE)));
    }

    @Test
    void onlyJumpFreightersAndRorqualsTakeEconomizersAndNoMoreThanTheirLowSlots() {
        assertEquals(3, RHEA.economizerSlots());
        assertEquals(0, ARCHON.economizerSlots());
        assertEquals(15_000, fuelForTenLightYears(ARCHON, new Economizers(3, Kind.PROTOTYPE)));
        assertEquals(19_373, fuelForTenLightYears(RHEA, new Economizers(4, Kind.PROTOTYPE)));
    }

    @Test
    void onlyBlackOpsJumpToCovertCynosuralFields() {
        assertTrue(PANTHER.jumpsToCovertCynos());
        assertFalse(RHEA.jumpsToCovertCynos());
    }

    @Test
    void aSkillThatIsNotTrainedCountsAsLevelZero() {
        assertEquals(new JumpSkills(5, 0, 4),
                JumpSkills.of(Map.of(JumpSkills.CALIBRATION, 5, JumpSkills.FREIGHTERS, 4)));
    }

    @Test
    void theWaitAndTheFatigueGrowFromJumpToJumpAsInEve() {
        List<JumpRest> freighter = JumpRest.after(List.of(10.0, 10.0, 10.0), RHEA.fatigueShare(), 0);
        assertEquals(new JumpRest(2, 20), freighter.get(0));
        assertEquals(new JumpRest(2, 36), freighter.get(1));
        assertEquals(3.4, freighter.get(2).cooldown(), 1e-9);
        assertEquals(68, freighter.get(2).fatigue(), 1e-9);

        List<JumpRest> carrier = JumpRest.after(List.of(7.0, 7.0), ARCHON.fatigueShare(), 0);
        assertEquals(new JumpRest(8, 80), carrier.get(0));
        assertEquals(new JumpRest(8, 300), carrier.get(1));
    }

    @Test
    void theWaitEndsAtHalfAnHourAndTheFatigueAtFiveHours() {
        assertEquals(List.of(new JumpRest(30, 300)), JumpRest.after(List.of(7.0), 1, 300));
        assertEquals(List.of(new JumpRest(12, 240)), JumpRest.after(List.of(1.0), 1, 120));
    }
}
