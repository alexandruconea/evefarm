package com.evefarm.ui;

import java.util.ArrayDeque;
import java.util.Deque;

final class StarMapHistory {

    record Place(int system, StarMapCamera.Spot spot, int tab) {
    }

    private static final int LONGEST = 100;

    private final Deque<Place> past = new ArrayDeque<>();
    private final Deque<Place> future = new ArrayDeque<>();
    private boolean closed;

    void clear() {
        past.clear();
        future.clear();
        closed = false;
    }

    void moved(Place from, Place to) {
        if (from.equals(to)) {
            return;
        }
        if (!closed) {
            remember(from);
        } else if (to.equals(past.peek())) {
            past.pop();
        }
        closed = false;
        future.clear();
    }

    void closed(Place place) {
        remember(place);
        closed = true;
        future.clear();
    }

    private void remember(Place place) {
        past.push(place);
        if (past.size() > LONGEST) {
            past.removeLast();
        }
    }

    Place previous() {
        return past.peek();
    }

    Place next() {
        return future.peek();
    }

    Place back(Place from) {
        if (!closed) {
            future.push(from);
        }
        closed = false;
        return past.pop();
    }

    Place forward(Place from) {
        remember(from);
        return future.pop();
    }
}
