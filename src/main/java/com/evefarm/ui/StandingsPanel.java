package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.StandingRow;
import com.evefarm.service.StandingService;
import com.formdev.flatlaf.FlatLaf;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongConsumer;

public final class StandingsPanel extends TabPanel {

    private static final String FACTIONS_KEY = "standingsFactions";
    private static final String AGENTS_KEY = "standingsAgents";
    private static final double DEFAULT_DIVIDER = 0.45;
    private static final int INDENT = 16;
    private static final String NO_AGENTS = "No standings with agents yet.";

    private final AppContext appContext;
    private final StandingsTableModel factionModel = StandingsTableModel.factionsAndCorporations();
    private final StandingsTableModel agentModel = StandingsTableModel.agents();
    private final JTable factionTable = new JTable();
    private final JTable agentTable = new JTable();
    private final JPanel factionFilters = new JPanel();
    private final JPanel agentFilters = new JPanel();
    private final JLabel factionCount = new JLabel("0 standings");
    private final JLabel agentCount = new JLabel("0 agents");
    private final JLabel agentTitle = new JLabel("Agents");
    private final JButton showAllAgentsButton = new JButton("Show All Agents");
    private final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
    private volatile Set<StandingRow> indented = Set.of();
    private volatile List<StandingRow> allRows = List.of();
    private volatile StandingRow selected;
    private StandingTarget pending;
    private StandingRow pendingAgent;
    private DataTablePanelSupport<StandingRow> factionSupport;
    private DataTablePanelSupport<StandingRow> agentSupport;

    public StandingsPanel(AppContext appContext, LongConsumer showAgentOnMap) {
        this.appContext = appContext;
        buildUi();
        postInit(showAgentOnMap);
    }

    private void postInit(LongConsumer showAgentOnMap) {
        factionSupport = new DataTablePanelSupport<>(appContext, FACTIONS_KEY, factionModel, factionTable,
                factionFilters, factionCount, "standings", this::loadFactionsAndCorporations);
        factionSupport.setOnRowsShown(this::revealPending);
        factionSupport.setEmptyText("No standings yet.\nRun Update > Standings to read them from EVE.\nA character "
                + "added before Isolated Tech read standings has to be added again in File > Characters...");
        agentSupport = new DataTablePanelSupport<>(appContext, AGENTS_KEY, agentModel, agentTable, agentFilters,
                agentCount, "agents", this::loadAgents);
        agentSupport.setOnRowsShown(this::revealPendingAgent);
        agentSupport.setEmptyText(NO_AGENTS);
        factionSupport.init();
        agentSupport.init();
        installColors(factionTable, factionModel, true);
        installColors(agentTable, agentModel, false);
        MapLink.install(agentTable, showAgentOnMap);

        factionTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                selectionChanged();
            }
        });
        installShowAllAgents();
        DividerMemory.install(split, appContext.settingsDao, SettingsDao.STANDINGS_DIVIDER, DEFAULT_DIVIDER);
        appContext.agentImportService.addImportListener(() -> SwingUtilities.invokeLater(() -> {
            if (isShowing()) {
                onShown();
            }
        }));
    }

    @Override
    void onOpenedAtStart() {
        onShown();
    }

    @Override
    public void onShown() {
        appContext.agentImportService.importInBackgroundIfMissing();
        factionTable.getRowSorter().setSortKeys(null);
        factionSupport.reload();
        agentSupport.reload();
    }

    @Override
    public void refreshCharacterFilter() {
        onShown();
    }

    private List<StandingRow> loadFactionsAndCorporations() {
        List<StandingRow> rows = appContext.standingService.getRows();
        allRows = rows;
        indented = StandingService.corporationsUnderTheirFaction(rows);
        return StandingService.factionsAndCorporations(rows);
    }

    void reveal(StandingTarget target) {
        pending = target;
    }

    private void revealPending() {
        StandingTarget target = pending;
        if (target == null) {
            return;
        }
        pending = null;
        List<StandingRow> rows = allRows;
        StandingRow agent = target.agentId() == null ? null
                : StandingService.standingWith(rows, target.agentId(), target.characterName()).orElse(null);
        String characterName = agent == null ? target.characterName() : agent.characterName();
        StandingRow group = target.groupIds().stream()
                .map(id -> StandingService.standingWith(rows, id, characterName).orElse(null))
                .filter(row -> row != null && (agent == null || row.characterId() == agent.characterId()))
                .findFirst()
                .orElse(null);
        if (group == null || !factionSupport.reveal(group::equals)) {
            factionTable.clearSelection();
        } else if (agent == null) {
            factionTable.requestFocusInWindow();
        }
        if (agent != null) {
            pendingAgent = agent;
            agentSupport.reload();
        }
    }

    private void revealPendingAgent() {
        StandingRow agent = pendingAgent;
        if (agent == null) {
            return;
        }
        pendingAgent = null;
        if (agentSupport.reveal(agent::equals)) {
            agentTable.requestFocusInWindow();
        }
    }

    private List<StandingRow> loadAgents() {
        return StandingService.agents(appContext.standingService.getRows(), selected);
    }

    private void selectionChanged() {
        StandingRow row = factionModel.shownAt(factionTable, factionTable.getSelectedRow());
        if (Objects.equals(row, selected)) {
            return;
        }
        selected = row;
        agentTitle.setText(row == null ? "Agents" : "Agents of " + row.name() + " - " + row.characterName());
        showAllAgentsButton.setVisible(row != null);
        agentSupport.setEmptyText(row == null ? NO_AGENTS : row.characterName() + " has no standings with agents of "
                + row.name() + " yet.");
        agentSupport.reload();
    }

    private void installShowAllAgents() {
        showAllAgentsButton.setVisible(false);
        showAllAgentsButton.addActionListener(e -> factionTable.clearSelection());
        factionTable.getInputMap(JComponent.WHEN_FOCUSED)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "showAllAgents");
        factionTable.getActionMap().put("showAllAgents", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                factionTable.clearSelection();
            }
        });
        factionTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (factionTable.rowAtPoint(e.getPoint()) < 0) {
                    factionTable.clearSelection();
                }
            }
        });
        factionTable.setToolTipText("Click a faction or corporation to see its agents on the right");
    }

    private void installColors(JTable table, StandingsTableModel model, boolean indentCorporations) {
        for (Class<?> type : List.of(Object.class, Integer.class, Long.class, EveEntity.class)) {
            TableCellRenderer defaultRenderer = table.getDefaultRenderer(type);
            table.setDefaultRenderer(type, (tbl, value, isSelected, hasFocus, row, column) -> {
                Component c = defaultRenderer.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row,
                        column);
                StandingRow standing = model.rowAt(tbl.convertRowIndexToModel(row));
                String key = model.columns().get(tbl.convertColumnIndexToModel(column)).key();
                if (!isSelected) {
                    Color color = "standing".equals(key) ? colorFor(standing.standing()) : null;
                    c.setForeground(color == null ? tbl.getForeground() : color);
                }
                if (indentCorporations && "name".equals(key) && indented.contains(standing)
                        && c instanceof JComponent component) {
                    component.setBorder(BorderFactory.createCompoundBorder(component.getBorder(),
                            BorderFactory.createEmptyBorder(0, INDENT, 0, 0)));
                }
                return c;
            });
        }
    }

    static Color colorFor(double standing) {
        boolean dark = FlatLaf.isLafDark();
        if (standing > 0) {
            return dark ? new Color(110, 170, 255) : new Color(21, 101, 192);
        }
        if (standing < 0) {
            return dark ? new Color(255, 110, 110) : new Color(198, 40, 40);
        }
        return null;
    }

    private void buildUi() {
        setLayout(new BorderLayout());

        JLabel factionTitle = new JLabel("Factions and corporations");
        Titles.bold(factionTitle);
        Titles.bold(agentTitle);
        showAllAgentsButton.putClientProperty("JButton.buttonType", "toolBarButton");
        int titleHeight = Math.max(agentTitle.getPreferredSize().height,
                showAllAgentsButton.getPreferredSize().height);
        JPanel factionHeader = titleRow(titleHeight, factionTitle);
        JPanel agentHeader = titleRow(titleHeight, agentTitle, showAllAgentsButton);

        split.setLeftComponent(side(factionHeader, factionFilters, factionTable, factionCount));
        split.setRightComponent(side(agentHeader, agentFilters, agentTable, agentCount));
        split.setResizeWeight(DEFAULT_DIVIDER);
        split.setBorder(BorderFactory.createEmptyBorder());

        add(split, BorderLayout.CENTER);
    }

    private static JPanel titleRow(int height, JComponent... parts) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.add(Box.createVerticalStrut(height));
        for (JComponent part : parts) {
            row.add(part);
        }
        return row;
    }

    private static JPanel side(JComponent title, JPanel filters, JTable table, JLabel count) {
        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.add(title, BorderLayout.NORTH);
        header.add(filters, BorderLayout.CENTER);
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(header, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(count, BorderLayout.SOUTH);
        return panel;
    }
}
