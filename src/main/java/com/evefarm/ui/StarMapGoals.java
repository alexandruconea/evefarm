package com.evefarm.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class StarMapGoals {

    private final Map<Long, List<Long>> sent = new HashMap<>();
    private List<Long> planned = List.of();

    void planned(Long system) {
        planned = system == null ? List.of() : List.of(system);
        if (system != null) {
            sent.clear();
        }
    }

    void sent(long character, List<Long> systems, boolean clearOthers) {
        List<Long> goals = clearOthers ? new ArrayList<>() : new ArrayList<>(of(character));
        goals.addAll(systems);
        sent.put(character, goals);
    }

    void reached(long character, long system) {
        List<Long> goals = of(character);
        int stop = goals.indexOf(system);
        if (stop >= 0) {
            sent.put(character, goals.subList(stop + 1, goals.size()));
        }
    }

    void forget() {
        planned = List.of();
        sent.clear();
    }

    List<Long> of(long character) {
        return sent.getOrDefault(character, planned);
    }
}
