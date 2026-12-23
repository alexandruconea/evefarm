package com.evefarm.ui.column;

import java.util.Comparator;

public final class NumericAwareComparator implements Comparator<Object> {

    public static final NumericAwareComparator INSTANCE = new NumericAwareComparator();

    private static final int BLANK = 0;
    private static final int NUMBER = 1;
    private static final int TEXT = 2;

    @Override
    public int compare(Object a, Object b) {
        CellNumber numberA = CellNumber.of(a);
        CellNumber numberB = CellNumber.of(b);
        if (numberA != null && numberB != null) {
            return Double.compare(numberA.value(), numberB.value());
        }
        String textA = a == null ? "" : a.toString();
        String textB = b == null ? "" : b.toString();
        int byKind = Integer.compare(kind(numberA, textA), kind(numberB, textB));
        return byKind != 0 ? byKind : textA.compareToIgnoreCase(textB);
    }

    private static int kind(CellNumber number, String text) {
        return number != null ? NUMBER : text.isBlank() ? BLANK : TEXT;
    }

    private NumericAwareComparator() {
    }
}
