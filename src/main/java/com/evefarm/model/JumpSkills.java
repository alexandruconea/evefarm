package com.evefarm.model;

import java.util.Map;

public record JumpSkills(int calibration, int conservation, int freighters) {

    public static final int CALIBRATION = 21_611;
    public static final int CONSERVATION = 21_610;
    public static final int FREIGHTERS = 29_029;
    public static final int MOST = 5;
    public static final JumpSkills ALL_AT_FIVE = new JumpSkills(MOST, MOST, MOST);

    public static JumpSkills of(Map<Integer, Integer> levels) {
        return new JumpSkills(levels.getOrDefault(CALIBRATION, 0), levels.getOrDefault(CONSERVATION, 0),
                levels.getOrDefault(FREIGHTERS, 0));
    }
}
