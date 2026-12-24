package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.TrackerSnapshot;
import com.evefarm.ui.column.ColumnDescriptions;
import com.evefarm.ui.column.ColumnWidthMemory;
import com.evefarm.util.DateUtil;
import com.evefarm.util.IskFormatter;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.Dimension;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class SnapshotManagerDialog extends JDialog {

    private final AppContext appContext;
    private final List<TrackerSnapshot> snapshots;
    private final Map<Long, String> characterNames;
    private final SnapshotTableModel tableModel;
    private final Runnable onChanged;
    private final JLabel countLabel = UiColors.mutedLabel(" ");

    public SnapshotManagerDialog(Window owner, AppContext appContext, List<TrackerSnapshot> snapshots,
                                  Runnable onChanged) {
        super(owner, "Manage Snapshots", ModalityType.APPLICATION_MODAL);
        this.appContext = appContext;
        this.snapshots = new ArrayList<>(snapshots);
        this.onChanged = onChanged;
        this.characterNames = new HashMap<>(appContext.characterService.listCharacters().stream()
                .collect(Collectors.toMap(EveCharacter::characterId, EveCharacter::characterName)));
        appContext.corporationService.corporations().forEach((id, corporation) ->
                characterNames.put(id, corporation.label()));
        this.tableModel = new SnapshotTableModel();
        buildUi();
        pack();
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        JTable table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        TableStyler.style(table);
        EveEntityCells.install(table, appContext.itemIconService);
        EmptyHint.in(table, "No snapshots in the dates chosen in the Tracker.");
        ColumnWidthMemory.install(table, "snapshots", appContext.tableColumnStateDao);
        TableStyler.packColumns(table);
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setPreferredSize(new Dimension(520, 320));

        JButton deleteButton = new JButton("Delete Selected", Icons.REMOVE);
        deleteButton.setEnabled(false);
        deleteButton.addActionListener(e -> deleteSelected(table));
        table.getSelectionModel().addListSelectionListener(e -> deleteButton.setEnabled(table.getSelectedRow() >= 0));
        showCount();

        Dialogs.fill(this, scrollPane, countLabel, Dialogs.closing(this, deleteButton, Dialogs.close(this)));
    }

    private void showCount() {
        countLabel.setText(snapshots.size() + (snapshots.size() == 1 ? " snapshot" : " snapshots"));
    }

    private void deleteSelected(JTable table) {
        int[] selectedRows = table.getSelectedRows();
        if (selectedRows.length == 0) {
            return;
        }
        int result = JOptionPane.showConfirmDialog(this,
                "Permanently delete " + selectedRows.length + " snapshot(s)? This cannot be undone.",
                "Delete Snapshots", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        List<TrackerSnapshot> toDelete = new ArrayList<>();
        for (int row : selectedRows) {
            toDelete.add(snapshots.get(table.convertRowIndexToModel(row)));
        }
        for (TrackerSnapshot snapshot : toDelete) {
            TrackerPanel.delete(appContext, snapshot);
        }
        snapshots.removeAll(toDelete);
        tableModel.fireTableDataChanged();
        showCount();
        onChanged.run();
    }

    private final class SnapshotTableModel extends AbstractTableModel implements ColumnDescriptions {
        private final String[] columns = {"Character", "Captured At", "Total"};
        private final String[] descriptions = {"The character or corporation the snapshot is for",
                "When the snapshot was taken, in your local time", "The total value in the snapshot"};

        @Override
        public int getRowCount() {
            return snapshots.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public String columnDescription(int column) {
            return descriptions[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? EveEntity.class : Object.class;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            TrackerSnapshot snapshot = snapshots.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> EveEntity.owner(characterNames.getOrDefault(snapshot.characterId(),
                        "#" + snapshot.characterId()), snapshot.characterId(), snapshot.corporation());
                case 1 -> DateUtil.formatWithSeconds(snapshot.capturedAt());
                case 2 -> IskFormatter.format(snapshot.totalValue());
                default -> "";
            };
        }
    }
}
