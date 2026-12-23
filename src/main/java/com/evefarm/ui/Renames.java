package com.evefarm.ui;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

final class Renames {

    private final Map<String, String> originals = new LinkedHashMap<>();

    Renames(Collection<String> names) {
        names.forEach(name -> originals.put(name, name));
    }

    void rename(String from, String to) {
        String original = originals.remove(from);
        if (original != null) {
            originals.put(to, original);
        }
    }

    void remove(String name) {
        originals.remove(name);
    }

    Map<String, String> all() {
        Map<String, String> renamed = new LinkedHashMap<>();
        originals.forEach((now, original) -> {
            if (!now.equals(original)) {
                renamed.put(original, now);
            }
        });
        return renamed;
    }
}
