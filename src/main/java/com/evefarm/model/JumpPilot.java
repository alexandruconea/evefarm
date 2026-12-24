package com.evefarm.model;

import java.util.Map;

public record JumpPilot(long characterId, String name, Map<Integer, Integer> levels) {

    public boolean hasSkills() {
        return !levels.isEmpty();
    }

    public boolean canFly(JumpShip ship) {
        return ship.skills().stream().allMatch(skill -> levels.getOrDefault(skill.skillId(), 0) >= skill.level());
    }

    public JumpSkills skills() {
        return JumpSkills.of(levels);
    }
}
