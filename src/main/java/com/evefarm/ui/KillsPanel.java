package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.KillDayTypeRow;
import com.evefarm.service.KillsReportService;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.io.File;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class KillsPanel extends TabPanel {

    private static final Logger LOG = Logger.getLogger(KillsPanel.class.getName());
    private static final String ALL_SYSTEMS = "All Systems";

    private final AppContext appContext;
    private final DefaultComboBoxModel<String> factionComboModel = new DefaultComboBoxModel<>();
    private final DefaultComboBoxModel<String> systemComboModel = new DefaultComboBoxModel<>();
    private final Map<String, JCheckBox> shipTypeCheckBoxes = new LinkedHashMap<>();
    private final AtomicInteger reloadGeneration = new AtomicInteger(0);

    private final JComboBox<String> factionCombo = new JComboBox<>();
    private final JComboBox<String> systemCombo = new JComboBox<>();
    private final CheckRows shipTypes = new CheckRows();
    private final JButton showButton = new JButton("Show", Icons.EYE);
    private final JButton exportPdfButton = new JButton("Export PDF...", Icons.DOCUMENT);

    private final KillsTableModel killsTableModel = new KillsTableModel();
    private final JTable killsTable = new JTable(killsTableModel);
    private final CharacterSelection characters;
    private final DateRangeControls dates;

    private boolean populatingFactionOptions;
    private boolean populatingSystemOptions;

    public KillsPanel(AppContext appContext) {
        this.appContext = appContext;
        characters = new CharacterSelection(appContext.characterService, appContext.itemIconService,
                this::reloadFactionOptions);
        dates = new DateRangeControls(this::reloadTable);
        buildUi();
        dates.choose("1 Month");
        refreshCharacterFilter();
    }

    private void buildUi() {
        setLayout(new BorderLayout());

        SortableTables.withWidths(killsTable, killsTableModel, "kills", appContext.tableColumnStateDao);
        EmptyHint.in(killsTable, "No NPC kills here.\nChoose other dates or another faction, or run Update > "
                + "NPC Kills to read your Gamelogs.");
        JPanel list = new JPanel(new BorderLayout());
        list.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 0));
        list.add(new JScrollPane(killsTable), BorderLayout.CENTER);
        add(list, BorderLayout.CENTER);
        add(sidebar(), BorderLayout.EAST);
    }

    private JPanel sidebar() {
        showButton.addActionListener(e -> reloadTable());
        exportPdfButton.addActionListener(e -> exportPdf());

        factionCombo.setModel(factionComboModel);
        ComboFilter.install(factionCombo);
        factionCombo.addActionListener(e -> {
            if (!populatingFactionOptions) {
                reloadSystemOptions(reloadGeneration.incrementAndGet());
            }
        });

        systemCombo.setModel(systemComboModel);
        ComboFilter.install(systemCombo);
        systemCombo.addActionListener(e -> {
            if (!populatingSystemOptions) {
                reloadShipTypeOptions(reloadGeneration.incrementAndGet());
            }
        });

        Sidebar sidebar = new Sidebar();
        dates.addTo(sidebar);
        sidebar.row(showButton);
        sidebar.row(exportPdfButton);
        sidebar.section("Kills");
        sidebar.field("Faction", factionCombo);
        sidebar.field("System", systemCombo);
        sidebar.section("Ship Types");
        sidebar.list(shipTypes, 1);
        characters.addTo(sidebar, 1);
        return sidebar;
    }

    @Override
    public void onShown() {
        reloadFactionOptions();
    }

    @Override
    public void refreshCharacterFilter() {
        characters.reload();
        reloadFactionOptions();
    }

    private Set<String> selectedFactionLabels() {
        String selected = (String) factionCombo.getSelectedItem();
        return selected == null ? Set.of() : Set.of(selected);
    }

    private String selectedSystemFilter() {
        String selected = (String) systemCombo.getSelectedItem();
        return (selected == null || ALL_SYSTEMS.equals(selected)) ? null : selected;
    }

    private Set<String> selectedNpcNames() {
        return shipTypeCheckBoxes.entrySet().stream()
                .filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    private void reloadFactionOptions() {
        int generation = reloadGeneration.incrementAndGet();
        Set<Long> characterIds = characters.selectedIds();
        String previouslySelected = (String) factionCombo.getSelectedItem();
        BackgroundLoader.load(generation, reloadGeneration,
                () -> appContext.killService.listFactionOptions(characterIds),
                factions -> applyFactionOptions(factions, previouslySelected, generation), "kill factions");
    }

    private void applyFactionOptions(List<String> factions, String previouslySelected, int generation) {
        populatingFactionOptions = true;
        try {
            factionComboModel.removeAllElements();
            for (String faction : factions) {
                factionComboModel.addElement(faction);
            }
            if (previouslySelected != null && factions.contains(previouslySelected)) {
                factionComboModel.setSelectedItem(previouslySelected);
            } else if (!factions.isEmpty()) {
                factionComboModel.setSelectedItem(factions.get(0));
            }
        } finally {
            populatingFactionOptions = false;
        }
        reloadSystemOptions(generation);
    }

    private void reloadSystemOptions(int generation) {
        Set<Long> characterIds = characters.selectedIds();
        Set<String> factionLabels = selectedFactionLabels();
        String previouslySelected = (String) systemCombo.getSelectedItem();
        BackgroundLoader.load(generation, reloadGeneration,
                () -> appContext.killService.listSystemOptions(characterIds, factionLabels),
                systems -> applySystemOptions(systems, previouslySelected, generation), "kill systems");
    }

    private void applySystemOptions(List<String> systems, String previouslySelected, int generation) {
        populatingSystemOptions = true;
        try {
            systemComboModel.removeAllElements();
            systemComboModel.addElement(ALL_SYSTEMS);
            for (String system : systems) {
                systemComboModel.addElement(system);
            }
            if (previouslySelected != null && (ALL_SYSTEMS.equals(previouslySelected) || systems.contains(previouslySelected))) {
                systemComboModel.setSelectedItem(previouslySelected);
            } else {
                systemComboModel.setSelectedItem(ALL_SYSTEMS);
            }
        } finally {
            populatingSystemOptions = false;
        }
        reloadShipTypeOptions(generation);
    }

    private void reloadShipTypeOptions(int generation) {
        Set<Long> characterIds = characters.selectedIds();
        Set<String> factionLabels = selectedFactionLabels();
        String systemFilter = selectedSystemFilter();
        BackgroundLoader.load(generation, reloadGeneration,
                () -> appContext.killService.listShipTypeOptions(characterIds, factionLabels, systemFilter),
                npcNames -> applyShipTypeOptions(npcNames, generation), "kill ship types");
    }

    private void applyShipTypeOptions(List<String> npcNames, int generation) {
        shipTypeCheckBoxes.clear();
        for (String npcName : npcNames) {
            JCheckBox checkBox = new JCheckBox(npcName, true);
            checkBox.addActionListener(e -> reloadTable());
            shipTypeCheckBoxes.put(npcName, checkBox);
        }
        shipTypes.show(shipTypeCheckBoxes.values());
        reloadTable(generation);
    }

    private void reloadTable() {
        reloadTable(reloadGeneration.incrementAndGet());
    }

    void refreshKills() {
        reloadTable();
    }

    private void reloadTable(int generation) {
        Set<Long> characterIds = characters.selectedIds();
        Set<String> factionLabels = selectedFactionLabels();
        Set<String> npcNames = selectedNpcNames();
        String systemFilter = selectedSystemFilter();
        Instant from = dates.from();
        Instant to = dates.to();
        BackgroundLoader.load(generation, reloadGeneration,
                () -> appContext.killService.listDayTypeRows(characterIds, factionLabels, npcNames, systemFilter,
                        from, to), rows -> {
                    killsTableModel.setRows(rows);
                    TableStyler.packColumns(killsTable);
                }, "the kills table");
    }

    private void exportPdf() {
        List<KillDayTypeRow> rows = killsTableModel.rows();

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Kills Report");
        String faction = (String) factionCombo.getSelectedItem();
        String slug = faction == null ? "kills" : faction.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        chooser.setSelectedFile(new File("kills-report-" + (slug.isBlank() ? "all" : slug) + ".pdf"));
        chooser.setFileFilter(new FileNameExtensionFilter("PDF document (*.pdf)", "pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File target = chooser.getSelectedFile();
        if (!target.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            target = new File(target.getParentFile(), target.getName() + ".pdf");
        }
        File finalTarget = target;

        KillsReportService.ReportFilters filters = new KillsReportService.ReportFilters(
                characters.label(),
                faction == null ? "(no faction)" : faction,
                (String) systemCombo.getSelectedItem(),
                dates.fromDate(),
                dates.toDate());

        exportPdfButton.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                appContext.killsReportService.generateReport(finalTarget.toPath(), filters, rows);
                return null;
            }

            @Override
            protected void done() {
                exportPdfButton.setEnabled(true);
                try {
                    get();
                    JOptionPane.showMessageDialog(KillsPanel.this,
                            "Report saved to:\n" + finalTarget,
                            "Export Kills Report", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    LOG.log(Level.WARNING, "Failed to generate kills report", cause);
                    JOptionPane.showMessageDialog(KillsPanel.this,
                            "Failed to generate the report: " + cause.getMessage(),
                            "Export Kills Report", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
