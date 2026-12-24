package com.evefarm.model;

import java.util.ArrayList;
import java.util.List;

public record JumpRest(double cooldown, double fatigue) {

    private static final double MOST_FATIGUE = 300;
    private static final double LEAST_FATIGUE = 10;
    private static final double COOLDOWN_SHARE = 0.1;

    public static List<JumpRest> after(List<Double> lightYears, double fatigueShare, double fatigueBefore) {
        List<JumpRest> rests = new ArrayList<>();
        double fatigue = fatigueBefore;
        for (double distance : lightYears) {
            double factor = 1 + distance * fatigueShare;
            JumpRest rest = new JumpRest(Math.max(fatigue * COOLDOWN_SHARE, factor),
                    Math.min(MOST_FATIGUE, Math.max(fatigue, LEAST_FATIGUE) * factor));
            rests.add(rest);
            fatigue = rest.fatigue() - rest.cooldown();
        }
        return rests;
    }
}
