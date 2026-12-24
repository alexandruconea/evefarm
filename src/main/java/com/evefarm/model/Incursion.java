package com.evefarm.model;

import java.util.List;

public record Incursion(String state, double influence, boolean boss, long stagingSystemId, List<Long> systemIds) {
}
