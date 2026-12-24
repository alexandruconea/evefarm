package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.Wormhole;
import com.evefarm.service.RoutePlanner;
import com.evefarm.service.RoutePlanner.Preference;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class StarMapRoute {

    private StarSystem from;
    private StarSystem to;
    private Preference preference = Preference.SHORTER;
    private final Set<Long> avoided = new LinkedHashSet<>();
    private final Set<Long> hubs = new TreeSet<>();
    private List<Integer> systems = List.of();
    private List<Integer> throughGates = List.of();
    private Shortcuts shortcuts = Shortcuts.NONE;

    void leaveFrom(StarSystem system) {
        from = system;
    }

    void goTo(StarSystem system) {
        to = system;
    }

    void prefer(Preference newPreference) {
        preference = newPreference;
    }

    void use(long hub, boolean used) {
        if (used) {
            hubs.add(hub);
        } else {
            hubs.remove(hub);
        }
    }

    void swap() {
        StarSystem previous = from;
        from = to;
        to = previous;
    }

    void clear() {
        from = null;
        to = null;
    }

    void avoid(long system) {
        avoided.add(system);
    }

    void stopAvoiding(long system) {
        avoided.remove(system);
    }

    void stopAvoidingAll() {
        avoided.clear();
    }

    void plan(StarMap map, List<Wormhole> open) {
        shortcuts = Shortcuts.of(map, open.stream().filter(hole -> hubs.contains(hole.hub())).toList());
        systems = plan(map, shortcuts);
        throughGates = shortcuts.systems().isEmpty() ? systems : plan(map, Shortcuts.NONE);
    }

    private List<Integer> plan(StarMap map, Shortcuts usable) {
        return isComplete() ? RoutePlanner.route(map, from.id(), to.id(), preference, avoided, usable) : List.of();
    }

    boolean isComplete() {
        return from != null && to != null;
    }

    StarSystem from() {
        return from;
    }

    StarSystem to() {
        return to;
    }

    Preference preference() {
        return preference;
    }

    Set<Long> avoided() {
        return avoided;
    }

    Set<Long> hubs() {
        return hubs;
    }

    List<Integer> systems() {
        return systems;
    }

    Shortcuts shortcuts() {
        return shortcuts;
    }

    private String hubsOnTheWay() {
        return IntStream.range(1, systems.size()).mapToObj(i -> shortcuts.leg(systems.get(i - 1), systems.get(i)))
                .flatMap(Optional::stream).map(Shortcuts.Leg::hub).distinct().collect(Collectors.joining(" and "));
    }

    String comparison() {
        if (systems.size() < 2 || shortcuts.systems().isEmpty()) {
            return "";
        }
        if (hubsOnTheWay().isEmpty()) {
            return "No wormhole makes this way better";
        }
        return throughGates.isEmpty() ? "No way there through stargates only"
                : jumps(throughGates.size() - 1) + " through stargates only";
    }

    private static String jumps(int count) {
        return count == 1 ? "1 jump" : count + " jumps";
    }

    String summary(StarMap map) {
        if (!isComplete()) {
            return " ";
        }
        if (systems.isEmpty()) {
            return "There is no way there through stargates" + (avoided.isEmpty() ? "." : " around the systems you "
                    + "avoid.");
        }
        int high = 0;
        int low = 0;
        int none = 0;
        for (int i : systems.subList(1, systems.size())) {
            StarSystem system = map.system(i);
            if (system.isHighSecurity()) {
                high++;
            } else if (system.isNullSecurity()) {
                none++;
            } else {
                low++;
            }
        }
        List<String> parts = new ArrayList<>();
        addCount(parts, high, "high");
        addCount(parts, low, "low");
        addCount(parts, none, "null");
        String through = hubsOnTheWay();
        return jumps(shortcuts.jumps(systems)) + (through.isEmpty() ? "" : " via " + through) + (parts.isEmpty() ? ""
                : "  ·  " + String.join(", ", parts) + (through.isEmpty() ? " security" : ""));
    }

    private static void addCount(List<String> parts, int count, String name) {
        if (count > 0) {
            parts.add(count + " " + name);
        }
    }
}
