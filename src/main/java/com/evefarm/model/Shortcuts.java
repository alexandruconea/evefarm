package com.evefarm.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class Shortcuts {

    public static final Shortcuts NONE = new Shortcuts();

    public record Leg(int to, List<Wormhole> holes) {

        public boolean isThroughHub() {
            return holes.size() > 1;
        }

        public String hub() {
            return holes.getFirst().hubName();
        }

        public long hubId() {
            return holes.getFirst().hub();
        }
    }

    private final Map<Integer, List<Wormhole>> holes = new TreeMap<>();
    private final Map<Integer, Map<Integer, Leg>> legs = new TreeMap<>();

    private Shortcuts() {
    }

    public static Shortcuts of(StarMap map, List<Wormhole> open) {
        Shortcuts shortcuts = new Shortcuts();
        for (Wormhole hole : open) {
            int hub = map.indexOf(hole.hub());
            int system = map.indexOf(hole.system());
            if (system < 0) {
                continue;
            }
            if (hub >= 0) {
                shortcuts.addHole(hub, hole);
                shortcuts.add(map, hub, new Leg(system, List.of(hole)));
                shortcuts.add(map, system, new Leg(hub, List.of(hole)));
            } else {
                for (Wormhole other : open) {
                    int end = map.indexOf(other.system());
                    if (other.hub() == hole.hub() && end >= 0 && end != system) {
                        shortcuts.add(map, system, new Leg(end, List.of(hole, other)));
                    }
                }
            }
            shortcuts.addHole(system, hole);
        }
        return shortcuts;
    }

    private void addHole(int system, Wormhole hole) {
        holes.computeIfAbsent(system, i -> new ArrayList<>()).add(hole);
    }

    private void add(StarMap map, int from, Leg leg) {
        if (!map.hasGate(from, leg.to())) {
            legs.computeIfAbsent(from, i -> new TreeMap<>())
                    .merge(leg.to(), leg, (a, b) -> a.holes().size() <= b.holes().size() ? a : b);
        }
    }

    public Set<Integer> systems() {
        return Collections.unmodifiableSet(holes.keySet());
    }

    public Map<Long, String> hubs() {
        Map<Long, String> hubs = new TreeMap<>();
        holes.values().forEach(here -> here.forEach(hole -> hubs.put(hole.hub(), hole.hubName())));
        return hubs;
    }

    public List<Long> hubsAt(int system) {
        return at(system).stream().map(Wormhole::hub).distinct().sorted().toList();
    }

    public List<Wormhole> at(int system) {
        return holes.getOrDefault(system, List.of());
    }

    public List<Leg> from(int system) {
        return List.copyOf(legs.getOrDefault(system, Map.of()).values());
    }

    public Optional<Leg> leg(int from, int to) {
        return Optional.ofNullable(legs.getOrDefault(from, Map.of()).get(to));
    }

    public int jumps(List<Integer> way) {
        int jumps = 0;
        for (int i = 1; i < way.size(); i++) {
            jumps += leg(way.get(i - 1), way.get(i)).map(leg -> leg.holes().size()).orElse(1);
        }
        return jumps;
    }
}
