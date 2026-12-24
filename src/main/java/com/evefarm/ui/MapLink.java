package com.evefarm.ui;

import javax.swing.JTable;
import javax.swing.table.TableModel;
import java.util.Optional;
import java.util.function.LongConsumer;
import java.util.stream.IntStream;

record MapLink(String name, Long agentId) implements LinkCells.Link, Comparable<MapLink> {

    static void install(JTable table, LongConsumer showAgent) {
        LinkCells.install(table, MapLink.class, Icons.ON_MAP, link -> showAgent.accept(link.agentId()));
        Clicks.twice(table, point -> LinkCells.underIcon(table, point) != null ? null
                : ofRow(table, table.rowAtPoint(point)).orElse(null), link -> showAgent.accept(link.agentId()));
    }

    static Optional<MapLink> ofRow(JTable table, int viewRow) {
        if (viewRow < 0) {
            return Optional.empty();
        }
        TableModel model = table.getModel();
        int row = table.convertRowIndexToModel(viewRow);
        return IntStream.range(0, model.getColumnCount()).mapToObj(column -> model.getValueAt(row, column))
                .filter(MapLink.class::isInstance).map(MapLink.class::cast).filter(MapLink::linked).findFirst();
    }

    @Override
    public boolean linked() {
        return agentId != null && name != null && !name.isBlank();
    }

    @Override
    public String hint() {
        return "Show " + name + " on the map";
    }

    @Override
    public int compareTo(MapLink other) {
        return String.CASE_INSENSITIVE_ORDER.compare(toString(), other.toString());
    }

    @Override
    public String toString() {
        return name == null ? "" : name;
    }
}
