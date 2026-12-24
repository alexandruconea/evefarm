package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.LoyaltyPointCheck;
import com.evefarm.model.LoyaltyPointRow;
import com.evefarm.model.LpOfferRow;
import com.evefarm.model.LpPurchase;
import com.evefarm.model.LpRequiredItem;
import com.evefarm.model.NpcCorporationRow;
import com.evefarm.model.SellingFees;
import com.evefarm.service.SellingFeesService;
import com.evefarm.ui.column.ColumnCopySupport;
import com.evefarm.ui.column.ColumnVisibilitySupport;
import com.evefarm.ui.filter.FilterBarPanel;
import com.evefarm.util.IskFormatter;
import com.evefarm.util.Text;
import com.formdev.flatlaf.FlatLaf;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.LayoutStyle;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LpStorePanel extends TabPanel {

    private static final Logger LOG = Logger.getLogger(LpStorePanel.class.getName());
    private static final String PANEL_KEY = "lpStore";
    private static final String NOT_ASKED = "Choose a corporation above and click Show Offers.";
    private static final String AVERAGE_PRICE_WARNING = "These are CCP's average prices, not the prices in Jita 4-4, so "
            + "the real profit can be very different. Choose Fuzzwork in Options > Settings, then click Show Offers again";

    private final AppContext appContext;
    private final LpStoreTableModel tableModel = new LpStoreTableModel();
    private EmptyHint hint;
    private String emptyText = "";
    private FilterBarPanel filterBarPanel;
    private TableRowSorter<LpStoreTableModel> sorter;

    private List<NpcCorporationRow> allCorporations = List.of();
    private long selectedCorporationId = -1;
    private int offerCount = 0;
    private double targetIskPerLp;
    private long yourLp = 0;
    private SellingFees sellingFees;
    private Set<Integer> averagePricedTypeIds = Set.of();

    private record PricedOffers(List<LpOfferRow> rows, SellingFees fees, Set<Integer> averagePricedTypeIds) {
    }

    public LpStorePanel(AppContext appContext) {
        this.appContext = appContext;
        initComponents();
        postInit();
    }

    private void postInit() {
        sorter = SortableTables.install(table, tableModel);
        TableStyler.style(table);
        EveEntityCells.install(table, appContext.itemIconService);
        hint = EmptyHint.in(table);
        installIskPerLpRenderer();
        ColumnVisibilitySupport.install(table, tableModel, PANEL_KEY, appContext.tableColumnStateDao);

        filterBarPanel = new FilterBarPanel(PANEL_KEY, tableModel.columnNames(), table, sorter,
                appContext.savedFilterDao);
        filterBarPanel.setOnFilterChanged(this::applyFilter);
        filterBarContainer.setLayout(new BorderLayout());
        filterBarContainer.add(filterBarPanel, BorderLayout.CENTER);

        refreshOffersButton.setIcon(Icons.REFRESH);
        setTargetButton.setIcon(Icons.TARGET);
        Titles.bold(yourLpLabel);
        ColumnCopySupport.install(table, tableModel, this::copyLpColumn, this::addOfferActions);

        characterCombo.addActionListener(e -> updateYourLpLabel());
        appContext.loyaltyPointService.addChangeListener(() -> SwingUtilities.invokeLater(this::updateYourLpLabel));
        ComboSizing.names(corporationCombo);
        ComboFilter.install(corporationCombo);
        corporationCombo.addActionListener(e -> onCorporationSelected());
        favoriteCheckBox.addActionListener(e -> onFavoriteToggled());
        refreshOffersButton.addActionListener(e -> fetchOffers());
        setTargetButton.addActionListener(e -> openTargetDialog());
        recordButton.setIcon(Icons.PACKAGE);
        recordButton.setEnabled(false);
        recordButton.setToolTipText("Note that you bought the selected offer, so the Purchases tab can tell you "
                + "the price you need to sell it without a loss");
        recordButton.addActionListener(e -> recordPurchase());
        table.getSelectionModel().addListSelectionListener(e -> recordButton.setEnabled(table.getSelectedRow() >= 0));
        historyButton.setIcon(Icons.CHART);
        historyButton.addActionListener(e -> LoyaltyPointHistoryDialog.open(
                SwingUtilities.getWindowAncestor(this), appContext));

        loadTargetIskPerLp();
        reloadCharacters(true);
        loadAllCorporations();
    }

    private void loadTargetIskPerLp() {
        targetIskPerLp = appContext.settingsDao.getDouble(SettingsDao.LP_STORE_TARGET_ISK_PER_LP,
                SettingsDao.DEFAULT_LP_STORE_TARGET_ISK_PER_LP);
    }

    private void openTargetDialog() {
        LpTargetDialog dialog = new LpTargetDialog(
                SwingUtilities.getWindowAncestor(this), appContext.settingsDao, () -> {
                    loadTargetIskPerLp();
                    updateWealthLabel();
                    table.repaint();
                });
        dialog.setVisible(true);
    }

    private void installIskPerLpRenderer() {
        TableCellRenderer defaultRenderer = table.getDefaultRenderer(Object.class);
        table.setDefaultRenderer(Object.class, (tbl, value, isSelected, hasFocus, row, column) -> {
            Component c = defaultRenderer.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
            if (!isSelected && targetIskPerLp > 0) {
                String key = tableModel.columns().get(tbl.convertColumnIndexToModel(column)).key();
                Color background = colorFor(iskPerLp(tableModel.rowAt(tbl.convertRowIndexToModel(row)), key));
                if (background != null) {
                    c.setBackground(background);
                }
            }
            return c;
        });
    }

    static Double iskPerLp(LpOfferRow row, String columnKey) {
        return switch (columnKey) {
            case "iskPerLpSell" -> row.iskPerLpSell();
            case "iskPerLpBuy" -> row.iskPerLpBuy();
            case "netIskPerLpSell" -> row.netIskPerLpSell();
            case "netIskPerLpBuy" -> row.netIskPerLpBuy();
            default -> null;
        };
    }

    private Color colorFor(Double iskPerLp) {
        if (iskPerLp == null) {
            return null;
        }
        boolean dark = FlatLaf.isLafDark();
        if (iskPerLp >= targetIskPerLp) {
            return dark ? new Color(27, 94, 32) : new Color(200, 230, 201);
        }
        return dark ? new Color(127, 29, 29) : new Color(255, 205, 210);
    }

    @Override
    void onOpenedAtStart() {
        onShown();
    }

    @Override
    public void onShown() {
        reloadCharacters(false);
        updateSellingFees();
    }

    @Override
    public void refreshCharacterFilter() {
        reloadCharacters(true);
        updateSellingFees();
    }

    private void updateSellingFees() {
        SellingFees fees = appContext.sellingFeesService.sellerFees();
        if (fees.equals(sellingFees)) {
            return;
        }
        showSellingFees(fees);
        tableModel.setRows(tableModel.rows().stream().map(row -> SellingFeesService.afterFees(row, fees)).toList());
        applyFilter();
    }

    private void showSellingFees(SellingFees fees) {
        sellingFees = fees;
        feesLabel.setText(feesText(fees));
    }

    static String feesText(SellingFees fees) {
        String seller = fees.characterName() == null ? "skills at level IV" : fees.characterName();
        return "Net columns: " + seller + ", sales tax " + percent(fees.salesTax()) + ", broker fee "
                + percent(fees.brokerFee());
    }

    private static String percent(double fraction) {
        return BigDecimal.valueOf(fraction * 100).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
                .toPlainString() + "%";
    }

    private void reloadCharacters(boolean selectMain) {
        characterCombo.reload(selectMain);
        updateYourLpLabel();
    }

    private void loadAllCorporations() {
        corporationCombo.setEnabled(false);
        new SwingWorker<List<NpcCorporationRow>, Void>() {
            @Override
            protected List<NpcCorporationRow> doInBackground() {
                return appContext.loyaltyPointService.listAllNpcCorporations();
            }

            @Override
            protected void done() {
                corporationCombo.setEnabled(true);
                try {
                    allCorporations = get();
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Couldn't load the NPC corporations", e);
                    allCorporations = List.of();
                }
                DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
                for (NpcCorporationRow corp : allCorporations) {
                    model.addElement(corp.corporationName());
                }
                corporationCombo.setModel(model);
                if (!allCorporations.isEmpty()) {
                    corporationCombo.setSelectedIndex(indexOfFavoriteCorporation());
                }
            }
        }.execute();
    }

    private int indexOfFavoriteCorporation() {
        String favoriteId = appContext.settingsDao.getOrDefault(SettingsDao.LP_STORE_FAVORITE_CORPORATION_ID, "");
        if (favoriteId.isBlank()) {
            return 0;
        }
        for (int i = 0; i < allCorporations.size(); i++) {
            if (favoriteId.equals(String.valueOf(allCorporations.get(i).corporationId()))) {
                return i;
            }
        }
        return 0;
    }

    private void onCorporationSelected() {
        int index = corporationCombo.getSelectedIndex();
        long newCorporationId = (index >= 0 && index < allCorporations.size())
                ? allCorporations.get(index).corporationId() : -1;
        boolean changed = newCorporationId != selectedCorporationId;
        selectedCorporationId = newCorporationId;
        updateYourLpLabel();
        if (!changed) {
            return;
        }
        updateFavoriteCheckBox();
        showNoOffers(NOT_ASKED);
    }

    private void showNoOffers(String text) {
        emptyText = text;
        tableModel.setRows(List.of());
        showAveragePriceWarning(Set.of());
        offerCount = 0;
        updateOfferCountLabel();
        applyFilter();
    }

    private void showAveragePriceWarning(Set<Integer> typeIds) {
        averagePricedTypeIds = typeIds;
        averagePriceLabel.setVisible(tableModel.rows().stream().anyMatch(row -> row.usesPriceOfAny(typeIds)));
    }

    private void updateFavoriteCheckBox() {
        String favoriteId = appContext.settingsDao.getOrDefault(SettingsDao.LP_STORE_FAVORITE_CORPORATION_ID, "");
        favoriteCheckBox.setSelected(!favoriteId.isBlank() && favoriteId.equals(String.valueOf(selectedCorporationId)));
    }

    private void onFavoriteToggled() {
        if (selectedCorporationId < 0) {
            favoriteCheckBox.setSelected(false);
            return;
        }
        appContext.settingsDao.set(SettingsDao.LP_STORE_FAVORITE_CORPORATION_ID,
                favoriteCheckBox.isSelected() ? String.valueOf(selectedCorporationId) : "");
    }

    private void fetchOffers() {
        if (selectedCorporationId < 0) {
            showNoOffers(NOT_ASKED);
            return;
        }
        if (tableModel.getRowCount() == 0) {
            showNoOffers("Reading the offers from EVE...");
        }
        long corporationId = selectedCorporationId;
        refreshOffersButton.setEnabled(false);
        new SwingWorker<PricedOffers, Void>() {
            @Override
            protected PricedOffers doInBackground() {
                SellingFees fees = appContext.sellingFeesService.sellerFees();
                List<LpOfferRow> rows = appContext.lpOfferPricingService.listPricedOffers(corporationId).stream()
                        .map(row -> SellingFeesService.afterFees(row, fees)).toList();
                return new PricedOffers(rows, fees, appContext.priceService.getAveragePricedTypeIds());
            }

            @Override
            protected void done() {
                refreshOffersButton.setEnabled(true);
                if (corporationId != selectedCorporationId) {
                    return;
                }
                try {
                    PricedOffers priced = get();
                    List<LpOfferRow> rows = priced.rows();
                    showSellingFees(priced.fees());
                    tableModel.setRows(rows);
                    showAveragePriceWarning(priced.averagePricedTypeIds());
                    offerCount = rows.size();
                    emptyText = "This corporation has no offers.";
                    TableStyler.packColumns(table);
                    applyFilter();
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Couldn't load the offers of corporation " + corporationId, e);
                    offerCount = -1;
                    emptyText = "Couldn't read the offers - see the log.";
                    applyFilter();
                }
                updateOfferCountLabel();
            }
        }.execute();
    }

    private void updateOfferCountLabel() {
        offerCountLabel.setText(offerCount < 0 ? "Failed to load offers" : offerCount + " offers");
    }

    private void updateYourLpLabel() {
        EveCharacter character = characterCombo.selectedCharacter();
        if (character == null || selectedCorporationId < 0) {
            yourLp = 0;
            yourLpLabel.setText("Your LP: -");
            yourLpLabel.setToolTipText(null);
            updateWealthLabel();
            return;
        }
        List<LoyaltyPointRow> balances = appContext.loyaltyPointService.getLoyaltyPoints(character.characterId());
        yourLp = balances.stream()
                .filter(b -> b.corporationId() == selectedCorporationId)
                .mapToLong(LoyaltyPointRow::loyaltyPoints)
                .findFirst().orElse(0);
        yourLpLabel.setText("Your LP: " + Text.count(yourLp));
        LoyaltyPointCheck check = appContext.loyaltyPointService.checks().get(character.characterId());
        yourLpLabel.setToolTipText(LpProductionPanel.syncText(check == null ? null : check.dataFrom(),
                check == null ? null : check.nextRead(), Instant.now(), ZoneId.systemDefault()));
        updateWealthLabel();
    }

    private void recordPurchase() {
        LpOfferRow offer = tableModel.shownAt(table, table.getSelectedRow());
        EveCharacter character = characterCombo.selectedCharacter();
        if (offer == null || character == null || selectedCorporationId < 0) {
            return;
        }
        LpPurchase base;
        try {
            base = appContext.lpPurchaseService.purchaseFrom(offer, 1, character.characterId(),
                    selectedCorporationId, (String) corporationCombo.getSelectedItem(), Instant.now(), null);
        } catch (IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Record Purchase", JOptionPane.ERROR_MESSAGE);
            return;
        }
        new LpPurchaseDialog(SwingUtilities.getWindowAncestor(this), "Record Purchase", base, purchase -> {
            appContext.lpPurchaseService.record(purchase);
            offerCountLabel.setText("Recorded " + purchase.offers() + " x " + offer.itemName()
                    + " - see the Purchases tab");
        }).setVisible(true);
    }

    private void addOfferActions(JPopupMenu menu, List<LpOfferRow> selectedRows) {
        JMenuItem severalTimes = new JMenuItem("Buy Several Times...", Icons.CALCULATOR);
        severalTimes.setToolTipText("What the offer really costs and makes when you buy it several times, from the "
                + "orders in Jita 4-4");
        severalTimes.setEnabled(selectedRows.size() == 1);
        severalTimes.addActionListener(e -> LpSeveralTimesDialog.open(SwingUtilities.getWindowAncestor(this),
                appContext, selectedRows.getFirst(),
                sellingFees != null ? sellingFees : appContext.sellingFeesService.sellerFees(), yourLp,
                selectedRows.getFirst().usesPriceOfAny(averagePricedTypeIds)));
        menu.addSeparator();
        menu.add(severalTimes);
    }

    private void updateWealthLabel() {
        if (yourLp <= 0 || targetIskPerLp <= 0) {
            wealthLabel.setText("Estimated Value: -");
            return;
        }
        wealthLabel.setText("Estimated Value: " + IskFormatter.format(yourLp * targetIskPerLp));
    }

    private String copyLpColumn(String columnKey, List<LpOfferRow> selectedRows) {
        if ("otherRequirements".equals(columnKey)) {
            return formatAsMultibuy(selectedRows, LpOfferRow::requiredItems);
        }
        if ("buildMaterials".equals(columnKey)) {
            return formatAsMultibuy(selectedRows, LpOfferRow::buildMaterials);
        }
        return null;
    }

    private String formatAsMultibuy(List<LpOfferRow> selectedRows, Function<LpOfferRow, List<LpRequiredItem>> items) {
        Map<String, Long> merged = new LinkedHashMap<>();
        for (LpOfferRow row : selectedRows) {
            for (LpRequiredItem item : items.apply(row)) {
                merged.merge(item.itemName(), item.quantity(), Long::sum);
            }
        }
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Long> entry : merged.entrySet()) {
            text.append(entry.getKey()).append('\t').append(entry.getValue()).append('\n');
        }
        return text.toString();
    }

    private void applyFilter() {
        sorter.setRowFilter(filterBarPanel.buildRowFilter());
        filterBarPanel.setRowCounts(table.getRowCount(), tableModel.getRowCount());
        hint.say(tableModel.getRowCount() == 0 ? emptyText : FilteredTable.NOTHING_MATCHES);
    }

    private CharacterCombo characterCombo;
    private JLabel characterLabel;
    private JComboBox<String> corporationCombo;
    private JLabel corporationLabel;
    private JCheckBox favoriteCheckBox;
    private JPanel filterBarContainer;
    private JScrollPane jScrollPane2;
    private JLabel offerCountLabel;
    private JButton refreshOffersButton;
    private JButton setTargetButton;
    private JButton historyButton;
    private JButton recordButton;
    private JTable table;
    private JLabel wealthLabel;
    private JLabel yourLpLabel;
    private JLabel feesLabel;
    private JLabel averagePriceLabel;

    private void initComponents() {

        characterLabel = new JLabel();
        characterCombo = new CharacterCombo(appContext.characterService);
        corporationLabel = new JLabel();
        corporationCombo = new JComboBox<>();
        favoriteCheckBox = new JCheckBox();
        yourLpLabel = new JLabel();
        wealthLabel = new JLabel();
        feesLabel = UiColors.mutedLabel(" ");
        feesLabel.setToolTipText("The Net columns take these off. The broker fee is the one in Jita 4-4: 3% less 0.3% "
                + "for each level of Broker Relations, less the standings with Caldari State and Caldari Navy. "
                + "Selling to buy orders has no broker fee");
        averagePriceLabel = new JLabel(AVERAGE_PRICE_WARNING);
        averagePriceLabel.setForeground(UiColors.danger());
        averagePriceLabel.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        averagePriceLabel.setToolTipText("CCP's price is an average over all of EVE. It has no separate sell and buy "
                + "price and can be far from what you pay or get in Jita 4-4. Right-click an offer and choose Buy "
                + "Several Times... to see it at the orders in Jita 4-4");
        averagePriceLabel.setVisible(false);
        refreshOffersButton = new JButton();
        setTargetButton = new JButton();
        historyButton = new JButton("LP History...");
        recordButton = new JButton("Record Purchase...");
        filterBarContainer = new JPanel();
        jScrollPane2 = new JScrollPane();
        table = new JTable();
        offerCountLabel = UiColors.mutedLabel("0 offers");

        characterLabel.setText("Character:");

        corporationLabel.setText("Corporation:");

        favoriteCheckBox.setText("Favorite");

        yourLpLabel.setText("Your LP: -");

        wealthLabel.setText("Estimated Value: -");

        refreshOffersButton.setText("Show Offers");

        setTargetButton.setText("Set ISK/LP Target...");

        jScrollPane2.setViewportView(table);

        JPanel controls = new JPanel(new WrapFlowLayout(0, 6));
        controls.add(WrapFlowLayout.group(characterLabel, characterCombo));
        controls.add(WrapFlowLayout.group(corporationLabel, corporationCombo, favoriteCheckBox));
        for (JButton button : List.of(refreshOffersButton, setTargetButton, historyButton, recordButton)) {
            controls.add(WrapFlowLayout.group(button));
        }

        GroupLayout layout = new GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(GroupLayout.Alignment.LEADING)
            .addComponent(controls)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
                    .addComponent(filterBarContainer, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jScrollPane2)
                    .addComponent(averagePriceLabel)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(offerCountLabel)
                        .addGap(18, 18, 18)
                        .addComponent(yourLpLabel)
                        .addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(wealthLabel)
                        .addGap(18, 18, 18)
                        .addComponent(feesLabel)
                        .addGap(0, 167, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(controls, GroupLayout.PREFERRED_SIZE, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE)
                .addComponent(filterBarContainer, GroupLayout.PREFERRED_SIZE, GroupLayout.DEFAULT_SIZE, GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, GroupLayout.DEFAULT_SIZE, 365, Short.MAX_VALUE)
                .addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(GroupLayout.Alignment.BASELINE)
                    .addComponent(offerCountLabel)
                    .addComponent(yourLpLabel)
                    .addComponent(wealthLabel)
                    .addComponent(feesLabel))
                .addComponent(averagePriceLabel)
                .addContainerGap())
        );
    }
}
