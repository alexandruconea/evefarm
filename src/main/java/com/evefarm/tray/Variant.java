package com.evefarm.tray;

import java.util.List;

record Variant(String signature, Object value) {

    static Variant of(String text) {
        return new Variant("s", text);
    }

    static Variant of(int number) {
        return new Variant("i", number);
    }

    static Variant of(boolean value) {
        return new Variant("b", value);
    }

    static Variant empty(String arraySignature) {
        return new Variant(arraySignature, List.of());
    }
}
