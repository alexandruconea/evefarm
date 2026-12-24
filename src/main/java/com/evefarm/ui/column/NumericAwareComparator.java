package com.evefarm.ui.column;

import java.util.Comparator;

public final class NumericAwareComparator implements Comparator<Object> {

    public static final NumericAwareComparator INSTANCE = new NumericAwareComparator();

    private static final int BLANK = 0;
    private static final int NUMBER = 1;
    private static final int TEXT = 2;

    record Cell(String text, CellNumber number) {

        static Cell of(Object value) {
            return value instanceof Cell cell ? cell
                    : new Cell(value == null ? "" : value.toString(), CellNumber.of(value));
        }

        private int kind() {
            return number != null ? NUMBER : text.isBlank() ? BLANK : TEXT;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    @Override
    public int compare(Object a, Object b) {
        Cell first = Cell.of(a);
        Cell second = Cell.of(b);
        if (first.number() != null && second.number() != null) {
            return Double.compare(first.number().value(), second.number().value());
        }
        int byKind = Integer.compare(first.kind(), second.kind());
        return byKind != 0 ? byKind : first.text().compareToIgnoreCase(second.text());
    }

    private NumericAwareComparator() {
    }
}
