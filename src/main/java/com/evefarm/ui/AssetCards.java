package com.evefarm.ui;

import com.evefarm.model.AssetRow;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.Isk;
import com.evefarm.ui.column.NumericAwareComparator;

import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.event.RowSorterEvent;
import javax.swing.table.TableRowSorter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

final class AssetCards extends CardTableModel<AssetCards.Line> {

    record Station(AssetRow.Place place, List<AssetRow> assets, double volume, double value) {

        private Station(AssetRow.Place place, List<AssetRow> assets) {
            this(place, assets, assets.stream().mapToDouble(AssetRow::totalVolume).sum(),
                    assets.stream().mapToDouble(AssetRow::totalValue).sum());
        }
    }

    record Line(Station station, AssetRow asset) {
    }

    private static final String VOLUME = "totalVolume";
    private static final String VALUE = "totalValue";
    private static final Comparator<Station> MOST_VALUABLE_FIRST =
            Comparator.comparingDouble(Station::value).reversed();

    private final TableRowSorter<ColumnTableModel<AssetRow>> assets;
    private final Set<Long> opened = new HashSet<>();
    private final Set<Long> closedWhileSearching = new HashSet<>();
    private List<Station> stations = List.of();
    private boolean replacing;

    AssetCards(ColumnTableModel<AssetRow> all) {
        super(all.columns().stream().map(AssetCards::column).toList());
        assets = SortableTables.sorterOf(all);
        all.addTableModelListener(e -> {
            replacing = true;
            try {
                assets.allRowsChanged();
            } finally {
                replacing = false;
            }
            group();
        });
        assets.addRowSorterListener(e -> {
            if (e.getType() == RowSorterEvent.Type.SORTED && !replacing) {
                group();
            }
        });
    }

    private static ColumnDef<Line> column(ColumnDef<AssetRow> of) {
        return new ColumnDef<>(of.key(), of.label(), of.type(), of.visibleByDefault(), line -> line.asset() == null
                ? sum(of.key(), line.station()) : of.getter().apply(line.asset()), of.description());
    }

    private static Object sum(String key, Station station) {
        return switch (key) {
            case VOLUME -> AssetsTableModel.formatVolume(station.volume());
            case VALUE -> Isk.of(station.value());
            default -> "";
        };
    }

    static boolean hasSum(String key) {
        return VOLUME.equals(key) || VALUE.equals(key);
    }

    TableRowSorter<ColumnTableModel<AssetRow>> assets() {
        return assets;
    }

    List<Station> stations() {
        return stations;
    }

    boolean isSearching() {
        return assets.getRowFilter() != null;
    }

    @Override
    boolean isHead(Line line) {
        return line.asset() == null;
    }

    @Override
    boolean isOpen(Line line) {
        Long id = line.station().place().id();
        return isSearching() ? !closedWhileSearching.contains(id) : opened.contains(id);
    }

    @Override
    void setOpen(Line line, boolean open) {
        Long id = line.station().place().id();
        Set<Long> marked = isSearching() ? closedWhileSearching : opened;
        if (open == isSearching()) {
            marked.remove(id);
        } else {
            marked.add(id);
        }
    }

    private void group() {
        if (!isSearching()) {
            closedWhileSearching.clear();
        }
        boolean first = lines().isEmpty();
        Map<AssetRow.Place, List<AssetRow>> byPlace = new LinkedHashMap<>();
        IntStream.range(0, assets.getViewRowCount()).map(assets::convertRowIndexToModel)
                .mapToObj(assets.getModel()::rowAt)
                .forEach(asset -> byPlace.computeIfAbsent(asset.place(), place -> new ArrayList<>()).add(asset));
        stations = byPlace.entrySet().stream().map(entry -> new Station(entry.getKey(), entry.getValue()))
                .sorted(order()).toList();
        if (first && stations.size() == 1) {
            opened.add(stations.getFirst().place().id());
        }
        List<Line> lines = new ArrayList<>();
        for (Station station : stations) {
            lines.add(new Line(station, null));
            station.assets().forEach(asset -> lines.add(new Line(station, asset)));
        }
        setLines(lines);
    }

    private Comparator<Station> order() {
        RowSorter.SortKey key = assets.getSortKeys().isEmpty() ? null : assets.getSortKeys().getFirst();
        Comparator<Station> chosen = key == null ? null : switch (columns().get(key.getColumn()).key()) {
            case "location" -> Comparator.comparing(station -> station.place().name(),
                    NumericAwareComparator.INSTANCE);
            case VOLUME -> Comparator.comparingDouble(Station::volume);
            case VALUE -> Comparator.comparingDouble(Station::value);
            default -> null;
        };
        if (chosen == null) {
            return MOST_VALUABLE_FIRST;
        }
        return (key.getSortOrder() == SortOrder.DESCENDING ? chosen.reversed() : chosen)
                .thenComparing(MOST_VALUABLE_FIRST);
    }

    RowSorter<AssetCards> headerSorter() {
        return new HeaderSorter();
    }

    private final class HeaderSorter extends RowSorter<AssetCards> {

        @Override
        public AssetCards getModel() {
            return AssetCards.this;
        }

        @Override
        public void toggleSortOrder(int column) {
            assets.toggleSortOrder(column);
            fireSortOrderChanged();
        }

        @Override
        public void setSortKeys(List<? extends SortKey> keys) {
            assets.setSortKeys(keys);
            fireSortOrderChanged();
        }

        @Override
        public List<? extends SortKey> getSortKeys() {
            return assets.getSortKeys();
        }

        @Override
        public int convertRowIndexToModel(int row) {
            return row;
        }

        @Override
        public int convertRowIndexToView(int row) {
            return row;
        }

        @Override
        public int getViewRowCount() {
            return getRowCount();
        }

        @Override
        public int getModelRowCount() {
            return getRowCount();
        }

        @Override
        public void modelStructureChanged() {
        }

        @Override
        public void allRowsChanged() {
        }

        @Override
        public void rowsInserted(int first, int last) {
        }

        @Override
        public void rowsDeleted(int first, int last) {
        }

        @Override
        public void rowsUpdated(int first, int last) {
        }

        @Override
        public void rowsUpdated(int first, int last, int column) {
        }
    }
}
