package com.evefarm.model;

import java.util.List;

public final class JumpShipFixture {

    public static final JumpShip.Fuel NITROGEN = new JumpShip.Fuel(17_888, "Nitrogen Isotopes", 0.03);
    public static final JumpShip.Fuel HELIUM = new JumpShip.Fuel(16_274, "Helium Isotopes", 0.03);
    public static final JumpShip RHEA = new JumpShip(28_844, "Rhea", 902, "Jump Freighter", 5, NITROGEN, 10_000,
            0.1, 12_000, 0.1, 3, true, List.of(new SkillRequirement(20_526, 4), new SkillRequirement(21_611, 1),
            new SkillRequirement(29_029, 1)));
    public static final JumpShip RORQUAL = new JumpShip(28_352, "Rorqual", 883, "Capital Industrial Ship", 5,
            new JumpShip.Fuel(17_887, "Oxygen Isotopes", 0.03), 4_000, 0, 10_000, 0.1, 4, false,
            List.of(new SkillRequirement(20_533, 2), new SkillRequirement(28_374, 1)));
    public static final JumpShip ARCHON = new JumpShip(23_757, "Archon", 547, "Carrier", 3.5, HELIUM, 3_000, 0,
            3_000, 1, 7, false, List.of(new SkillRequirement(20_533, 1), new SkillRequirement(24_311, 1)));
    public static final JumpShip PANTHER = new JumpShip(22_440, "Panther", 898, "Black Ops", 4,
            new JumpShip.Fuel(17_889, "Hydrogen Isotopes", 0.03), 700, 0, 2_150, 0.25, 5, true,
            List.of(new SkillRequirement(3_337, 5), new SkillRequirement(28_656, 1)));

    private JumpShipFixture() {
    }
}
