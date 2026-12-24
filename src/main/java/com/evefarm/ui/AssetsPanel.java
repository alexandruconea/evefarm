package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.AssetDao;
import com.evefarm.model.AssetRow;
import com.evefarm.util.DateUtil;
import com.evefarm.util.IskFormatter;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

public final class AssetsPanel extends TabPanel {

    private static final String PANEL_KEY = "assets";

    private record Snapshot(String month, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record Loaded(List<AssetDao.ArchivedMonth> months, List<AssetRow> rows) {
    }

    private static final Snapshot CURRENT = new Snapshot(null, "Current assets");

    private final AppContext appContext;
    private final AssetsTableModel assets = new AssetsTableModel();
    private final AssetCards stations = new AssetCards(assets);
    private final AtomicInteger loadGeneration = new AtomicInteger();
    private final FilteredTable<AssetRow> filteredTable;
    private final JLabel totalLabel = new JLabel("Total: " + IskFormatter.format(0));
    private final JLabel whereLabel = UiColors.mutedLabel(" ");
    private final JComboBox<Snapshot> snapshotCombo = new JComboBox<>();
    private boolean updatingSnapshots;
    private String shownMonth;

    public AssetsPanel(AppContext appContext) {
        this.appContext = appContext;
        AssetsTable table = new AssetsTable(stations, appContext.itemIconService);
        JPanel filterBarContainer = new JPanel();
        filteredTable = new FilteredTable<>(appContext, PANEL_KEY, assets, stations.assets(), table,
                filterBarContainer, this::showTotal);
        filteredTable.setEmptyText("No assets yet.\nRun Update > Assets to read them from EVE.");
        table.showAsCards();
        JPanel folds = new JPanel(new BorderLayout());
        folds.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        folds.add(ButtonSizing.row(6, table.openAll("Show what is in every station"),
                table.closeAll("Show only the stations")), BorderLayout.NORTH);
        filterBarContainer.add(folds, BorderLayout.EAST);

        snapshotCombo.setPrototypeDisplayValue(new Snapshot("2026-09", "September 2026 (saved 2026-09-30 23:59)"));
        ComboSizing.options(snapshotCombo);
        snapshotCombo.addItem(CURRENT);
        snapshotCombo.addActionListener(e -> {
            if (!updatingSnapshots) {
                loadRowsFromDatabase();
            }
        });
        JPanel bottomBar = new JPanel(new BorderLayout(12, 0));
        bottomBar.add(Rows.of(12, totalLabel, whereLabel), BorderLayout.CENTER);
        bottomBar.add(Rows.of(6, new JLabel("Show:"), snapshotCombo), BorderLayout.EAST);
        FilteredTable.layOut(this, filterBarContainer, new JScrollPane(table), bottomBar);

        loadRowsFromDatabase();
    }

    @Override
    public void onShown() {
        loadRowsFromDatabase();
    }

    @Override
    public void refreshCharacterFilter() {
        loadRowsFromDatabase();
    }

    private void loadRowsFromDatabase() {
        Snapshot snapshot = (Snapshot) snapshotCombo.getSelectedItem();
        String month = snapshot == null ? null : snapshot.month();
        BackgroundLoader.load(loadGeneration, () -> new Loaded(appContext.assetService.getArchivedMonths(),
                month == null ? Stream.concat(appContext.assetService.getAssetRows().stream(),
                        appContext.corporationService.assetRows().stream()).toList()
                        : appContext.assetService.getArchivedAssetRows(month)), loaded -> {
            showSnapshots(loaded.months(), month);
            shownMonth = month;
            filteredTable.showRows(loaded.rows());
        }, "assets", failure -> totalLabel.setText("Couldn't load assets - see the log"));
    }

    private void showTotal() {
        totalLabel.setText((shownMonth == null ? "Total: " : "Total in " + monthName(shownMonth) + ": ")
                + IskFormatter.format(assets.totalValue()));
        int count = stations.stations().size();
        String where = count == 1 ? "in 1 location" : "in " + count + " locations";
        whereLabel.setText(count == 0 ? " " : !stations.isSearching() ? where
                : "Found: " + IskFormatter.format(stations.stations().stream()
                        .mapToDouble(AssetCards.Station::value).sum()) + " " + where);
    }

    private void showSnapshots(List<AssetDao.ArchivedMonth> months, String selectedMonth) {
        updatingSnapshots = true;
        try {
            snapshotCombo.removeAllItems();
            snapshotCombo.addItem(CURRENT);
            Snapshot selected = CURRENT;
            for (AssetDao.ArchivedMonth month : months) {
                Snapshot snapshot = new Snapshot(month.month(), monthName(month.month()) + " (saved "
                        + DateUtil.formatIsoInstant(month.lastSavedAt()) + ")");
                snapshotCombo.addItem(snapshot);
                if (month.month().equals(selectedMonth)) {
                    selected = snapshot;
                }
            }
            snapshotCombo.setSelectedItem(selected);
        } finally {
            updatingSnapshots = false;
        }
    }

    static String monthName(String month) {
        try {
            return YearMonth.parse(month).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US));
        } catch (DateTimeParseException e) {
            return month;
        }
    }
}
