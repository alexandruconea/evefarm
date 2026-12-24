package com.evefarm.tray;

import java.util.ArrayList;
import java.util.List;

final class DBusTypes {

    private DBusTypes() {
    }

    static int alignment(String type) {
        return switch (type.charAt(0)) {
            case 'y', 'g', 'v' -> 1;
            case 'n', 'q' -> 2;
            case 'x', 't', 'd', '(', '{' -> 8;
            default -> 4;
        };
    }

    static String inside(String struct) {
        return struct.substring(1, struct.length() - 1);
    }

    static List<String> split(String signature) {
        List<String> types = new ArrayList<>();
        int start = 0;
        while (start < signature.length()) {
            int end = end(signature, start);
            types.add(signature.substring(start, end));
            start = end;
        }
        return types;
    }

    private static int end(String signature, int start) {
        int end = start;
        while (signature.charAt(end) == 'a') {
            end++;
        }
        int open = 0;
        do {
            switch (signature.charAt(end++)) {
                case '(', '{' -> open++;
                case ')', '}' -> open--;
                default -> {
                }
            }
        } while (open > 0);
        return end;
    }
}
