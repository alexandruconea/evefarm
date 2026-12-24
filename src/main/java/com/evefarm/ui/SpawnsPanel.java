package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.CharacterContribution;
import com.evefarm.model.SpawnRow;
import com.evefarm.ui.column.ColumnWidthMemory;
import com.evefarm.util.DateUtil;
import com.evefarm.util.IskFormatter;
import com.evefarm.util.Text;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class SpawnsPanel extends TabPanel {

    private static final String PANEL_KEY = "spawns";
    private static final String SAVE_TITLE = "Save Spawns Report";
    private static final String NONE_SELECTED = "Select a spawn above to see its NPCs.";

    private final AppContext appContext;
    private final SpawnsTableModel tableModel = new SpawnsTableModel();
    private final JTable table = new JTable();
    private final JPanel filterBarContainer = new JPanel();
    private final JLabel countLabel = new JLabel("0 spawns");
    private final JButton saveButton = new JButton("Save as .txt...", Icons.DOCUMENT);
    private final SpawnTableModel detailModel = new SpawnTableModel();
    private final JTable detailTable = new JTable(detailModel);
    private final EmptyHint detailHint = EmptyHint.in(detailTable, NONE_SELECTED);
    private final JLabel detailHeader = Titles.section(" ");
    private final JLabel fightersLabel = new JLabel(" ");
    private final AtomicInteger detailGeneration = new AtomicInteger();
    private final DataTablePanelSupport<SpawnRow> support;

    public SpawnsPanel(AppContext appContext) {
        this.appContext = appContext;
        buildUi();
        support = new DataTablePanelSupport<>(appContext, PANEL_KEY, tableModel, table, filterBarContainer,
                countLabel, "spawns", appContext.officerService::listAllSpawns);
        support.setOnRowsShown(() -> saveButton.setEnabled(table.getRowCount() > 0));
        support.setEmptyText("No spawns yet.\nIsolated Tech reads them from your Gamelogs. Run Update > NPC Kills to "
                + "read them now.");
        support.init();
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showDetail(selectedRow());
            }
        });
    }

    public void onShown() {
        support.reload();
    }

    private void buildUi() {
        setLayout(new BorderLayout());

        JPanel listPanel = new JPanel(new BorderLayout(0, 6));
        listPanel.add(filterBarContainer, BorderLayout.NORTH);
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        saveButton.setEnabled(false);
        saveButton.setToolTipText("Save the spawns shown in the list, each with its NPCs, to a text file");
        saveButton.addActionListener(e -> saveReport());
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(countLabel, BorderLayout.WEST);
        footer.add(saveButton, BorderLayout.EAST);
        listPanel.add(footer, BorderLayout.SOUTH);

        detailHeader.setVisible(false);
        detailHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        fightersLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        fightersLabel.putClientProperty("html.disable", Boolean.TRUE);
        fightersLabel.setVisible(false);
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 0));
        headerPanel.add(detailHeader);
        headerPanel.add(fightersLabel);
        TableStyler.style(detailTable);
        ColumnWidthMemory.install(detailTable, "spawnMembers", appContext.tableColumnStateDao);
        JPanel detailPanel = new JPanel(new BorderLayout());
        detailPanel.add(headerPanel, BorderLayout.NORTH);
        detailPanel.add(new JScrollPane(detailTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listPanel, detailPanel);
        split.setResizeWeight(0.65);
        split.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        add(split, BorderLayout.CENTER);
    }

    static String headline(SpawnRow spawn) {
        return DateUtil.formatEveMinute(spawn.startedAt()) + " EVE  ·  "
                + (spawn.solarSystem() == null ? "Unknown system" : spawn.solarSystem()) + "  ·  "
                + spawn.kind() + "  ·  " + spawn.killed() + " killed"
                + (spawn.bounty() > 0 ? "  ·  " + IskFormatter.format(spawn.bounty()) : "")
                + "  ·  " + SpawnsTableModel.duration(spawn.durationSeconds());
    }

    static String fightersDescription(List<CharacterContribution> contributions) {
        StringBuilder text = new StringBuilder("Fought by ");
        for (int i = 0; i < contributions.size(); i++) {
            CharacterContribution contribution = contributions.get(i);
            if (i > 0) {
                text.append("  ·  ");
            }
            text.append(contribution.characterName()).append(": ").append(contribution.kills())
                    .append(contribution.kills() == 1 ? " kill" : " kills");
            if (contribution.bounty() > 0) {
                text.append(", ").append(IskFormatter.format(contribution.bounty()));
            }
            text.append(", ").append(Text.count(contribution.damageDealt())).append(" damage");
        }
        return text.toString();
    }

    private void saveReport() {
        List<SpawnRow> spawns = support.visibleRows();
        if (spawns.isEmpty()) {
            return;
        }
        TextReportSaver.save(this, SAVE_TITLE, "spawns-" + LocalDate.now() + ".txt",
                () -> SpawnReport.lines(spawns, spawn -> appContext.officerService.listSpawn(spawn.encounterIds()),
                        Instant.now()),
                busy -> saveButton.setEnabled(!busy && table.getRowCount() > 0));
    }

    private SpawnRow selectedRow() {
        return tableModel.shownAt(table, table.getSelectedRow());
    }

    private void showDetail(SpawnRow spawn) {
        int generation = detailGeneration.incrementAndGet();
        if (spawn == null) {
            detailHint.say(NONE_SELECTED);
            detailHeader.setVisible(false);
            fightersLabel.setVisible(false);
            detailModel.setRows(List.of());
            return;
        }
        detailHint.say("");
        detailHeader.setVisible(true);
        fightersLabel.setText(fightersDescription(spawn.contributions()));
        fightersLabel.setVisible(spawn.contributions().size() > 1);
        detailHeader.setText(headline(spawn));
        BackgroundLoader.load(generation, detailGeneration,
                () -> appContext.officerService.listSpawn(spawn.encounterIds()), members -> {
                    detailModel.setRows(members);
                    TableStyler.packColumns(detailTable);
                }, "the NPCs of a spawn");
    }
}
