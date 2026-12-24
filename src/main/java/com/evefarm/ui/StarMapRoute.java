package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.service.RoutePlanner;
import com.evefarm.service.RoutePlanner.Preference;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class StarMapRoute {

    private StarSystem from;
    private StarSystem to;
    private Preference preference = Preference.SHORTER;
    private final Set<Long> avoided = new LinkedHashSet<>();
    private List<Integer> systems = List.of();

    void leaveFrom(StarSystem system) {
        from = system;
    }

    void goTo(StarSystem system) {
        to = system;
    }

    void prefer(Preference newPreference) {
        preference = newPreference;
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

    void plan(StarMap map) {
        systems = isComplete() ? RoutePlanner.route(map, from.id(), to.id(), preference, avoided) : List.of();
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

    List<Integer> systems() {
        return systems;
    }

    String summary(StarMap map) {
        if (!isComplete()) {
            return " ";
        }
        if (systems.isEmpty()) {
            return "There is no way there through stargates" + (avoided.isEmpty() ? "." : " around the systems you "
                    + "avoid.");
        }
        int jumps = systems.size() - 1;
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
        return (jumps == 1 ? "1 jump" : jumps + " jumps") + (parts.isEmpty() ? "" : "  ·  " + String.join(", ", parts)
                + " security");
    }

    private static void addCount(List<String> parts, int count, String name) {
        if (count > 0) {
            parts.add(count + " " + name);
        }
    }
}
