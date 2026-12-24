package com.evefarm.desktop;

import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Map;

final class KeyCodes {

    record Codes(String name, int x11, int windows) {
    }

    private static final Map<Integer, Codes> KEYS = new HashMap<>();

    static {
        for (int i = 0; i < 26; i++) {
            KEYS.put(KeyEvent.VK_A + i, new Codes(String.valueOf((char) ('A' + i)), 'a' + i, 'A' + i));
        }
        for (int i = 0; i < 10; i++) {
            KEYS.put(KeyEvent.VK_0 + i, new Codes(String.valueOf(i), '0' + i, '0' + i));
            KEYS.put(KeyEvent.VK_NUMPAD0 + i, new Codes("Num " + i, 0xFFB0 + i, 0x60 + i));
        }
        for (int i = 0; i < 12; i++) {
            KEYS.put(KeyEvent.VK_F1 + i, new Codes("F" + (i + 1), 0xFFBE + i, 0x70 + i));
            KEYS.put(KeyEvent.VK_F13 + i, new Codes("F" + (i + 13), 0xFFCA + i, 0x7C + i));
        }
        put(KeyEvent.VK_TAB, "Tab", 0xFF09, 0x09);
        put(KeyEvent.VK_SPACE, "Space", ' ', 0x20);
        put(KeyEvent.VK_PAGE_UP, "Page Up", 0xFF55, 0x21);
        put(KeyEvent.VK_PAGE_DOWN, "Page Down", 0xFF56, 0x22);
        put(KeyEvent.VK_END, "End", 0xFF57, 0x23);
        put(KeyEvent.VK_HOME, "Home", 0xFF50, 0x24);
        put(KeyEvent.VK_LEFT, "Left", 0xFF51, 0x25);
        put(KeyEvent.VK_UP, "Up", 0xFF52, 0x26);
        put(KeyEvent.VK_RIGHT, "Right", 0xFF53, 0x27);
        put(KeyEvent.VK_DOWN, "Down", 0xFF54, 0x28);
        put(KeyEvent.VK_INSERT, "Insert", 0xFF63, 0x2D);
        put(KeyEvent.VK_DELETE, "Delete", 0xFFFF, 0x2E);
        put(KeyEvent.VK_PAUSE, "Pause", 0xFF13, 0x13);
        put(KeyEvent.VK_SCROLL_LOCK, "Scroll Lock", 0xFF14, 0x91);
        put(KeyEvent.VK_MULTIPLY, "Num *", 0xFFAA, 0x6A);
        put(KeyEvent.VK_ADD, "Num +", 0xFFAB, 0x6B);
        put(KeyEvent.VK_SUBTRACT, "Num -", 0xFFAD, 0x6D);
        put(KeyEvent.VK_DIVIDE, "Num /", 0xFFAF, 0x6F);
        put(KeyEvent.VK_SEMICOLON, ";", ';', 0xBA);
        put(KeyEvent.VK_EQUALS, "=", '=', 0xBB);
        put(KeyEvent.VK_COMMA, ",", ',', 0xBC);
        put(KeyEvent.VK_MINUS, "-", '-', 0xBD);
        put(KeyEvent.VK_PERIOD, ".", '.', 0xBE);
        put(KeyEvent.VK_SLASH, "/", '/', 0xBF);
        put(KeyEvent.VK_BACK_QUOTE, "`", '`', 0xC0);
        put(KeyEvent.VK_OPEN_BRACKET, "[", '[', 0xDB);
        put(KeyEvent.VK_BACK_SLASH, "\\", '\\', 0xDC);
        put(KeyEvent.VK_CLOSE_BRACKET, "]", ']', 0xDD);
        put(KeyEvent.VK_QUOTE, "'", '\'', 0xDE);
    }

    private static void put(int key, String name, int x11, int windows) {
        KEYS.put(key, new Codes(name, x11, windows));
    }

    static Codes of(int key) {
        return KEYS.get(key);
    }

    private KeyCodes() {
    }
}
