package com.evefarm.service;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

public final class RoutePlanner {

    public static final long ZARZAKH = 30_100_000L;
    private static final double SAFE_JUMP = 0.9;
    private static final double PENALTY = Math.exp(0.15 * 50);
    private static final double THROUGH_A_HUB = 1;

    public enum Preference {
        SHORTER("Shorter", "The fewest jumps"),
        SAFER("Safer", "Stays in high security space wherever it can, even when it takes more jumps"),
        LESS_SECURE("Less secure", "Stays in low security space wherever it can");

        private final String label;
        private final String description;

        Preference(String label, String description) {
            this.label = label;
            this.description = description;
        }

        public String description() {
            return description;
        }

        @Override
        public String toString() {
            return label;
        }

        double cost(StarSystem system) {
            return switch (this) {
                case SHORTER -> 1;
                case SAFER -> system.isNullSecurity() ? 2 * PENALTY : system.isHighSecurity() ? SAFE_JUMP : PENALTY;
                case LESS_SECURE -> system.isNullSecurity() ? 2 * PENALTY
                        : system.isHighSecurity() ? PENALTY : SAFE_JUMP;
            };
        }
    }

    private record Step(int system, double cost) {
    }

    public static List<Integer> route(StarMap map, long fromId, long toId, Preference preference,
                                      Set<Long> avoided, Shortcuts shortcuts) {
        int from = map.indexOf(fromId);
        int to = map.indexOf(toId);
        if (from < 0 || to < 0) {
            return List.of();
        }
        Set<Long> hubs = shortcuts.hubs().keySet();
        double[] costs = new double[map.size()];
        int[] previous = new int[map.size()];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        Arrays.fill(previous, -1);
        costs[from] = 0;
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> a.cost() == b.cost()
                ? Integer.compare(a.system(), b.system()) : Double.compare(a.cost(), b.cost()));
        open.add(new Step(from, 0));
        while (!open.isEmpty()) {
            Step step = open.poll();
            if (step.system() == to) {
                return walkBack(previous, to);
            }
            if (step.cost() > costs[step.system()]) {
                continue;
            }
            List<Step> ways = new ArrayList<>();
            for (int next : map.neighbors(step.system())) {
                ways.add(new Step(next, 0));
            }
            for (Shortcuts.Leg leg : shortcuts.from(step.system())) {
                ways.add(new Step(leg.to(), leg.isThroughHub() ? THROUGH_A_HUB : 0));
            }
            for (Step way : ways) {
                int next = way.system();
                StarSystem system = map.system(next);
                if (next != to && (system.id() == ZARZAKH || avoided.contains(system.id()))) {
                    continue;
                }
                double cost = step.cost() + way.cost()
                        + (hubs.contains(system.id()) ? THROUGH_A_HUB : preference.cost(system));
                if (cost < costs[next]) {
                    costs[next] = cost;
                    previous[next] = step.system();
                    open.add(new Step(next, cost));
                }
            }
        }
        return List.of();
    }

    private static List<Integer> walkBack(int[] previous, int to) {
        List<Integer> route = new ArrayList<>();
        for (int system = to; system >= 0; system = previous[system]) {
            route.addFirst(system);
        }
        return route;
    }

    private RoutePlanner() {
    }
}
