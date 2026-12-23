package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.BlueprintChoice;
import com.evefarm.model.BlueprintRow;
import com.evefarm.model.CharacterRole;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.SellingFees;
import com.evefarm.model.SolarSystem;
import com.evefarm.model.StructureRig;
import com.evefarm.model.TradeHub;
import com.evefarm.model.TypeQuantity;
import com.evefarm.service.BuildPlanner;
import com.evefarm.service.BuildPlanner.Plan;
import com.evefarm.service.IndustryCalculator;
import com.evefarm.service.IndustryCalculator.Invention;
import com.evefarm.service.IndustryCalculator.MaterialLine;
import com.evefarm.service.IndustryCalculator.Structure;
import com.evefarm.service.StructureRigs;
import com.evefarm.service.BlueprintService;
import com.evefarm.service.IndustryService;
import com.evefarm.service.TradeHubService;
import com.evefarm.ui.column.ColumnCopySupport;
import com.evefarm.util.DateUtil;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class IndustryPanel extends TabPanel {

    private static final Logger LOG = Logger.getLogger(IndustryPanel.class.getName());
    private static final String MATERIALS_KEY = "industryMaterials";
    private static final String DECRYPTORS_KEY = "industryDecryptors";
    private static final String BUILD_KEY = "industryBuildOrBuy";
    private static final String SHOPPING_KEY = "industryShoppingList";
    private static final String CHAIN_KEY = "industryChain";
    private static final String MARKETS_KEY = "industryTradeHubs";
    private static final int SYSTEM_SUGGESTIONS = 12;
    private static final int DEFAULT_COMPONENT_ME = 10;
    private static final int DEFAULT_COMPONENT_TE = 20;
    private static final int RIG_BUTTON_WIDTH = 170;

    private final AppContext appContext;
    private final JLabel blueprintLabel = new JLabel("No blueprint chosen");
    private final JButton chooseButton = new JButton("Choose...");
    private final CharacterCombo characterCombo;
    private final JSpinner runsSpinner = Inputs.whole(new SpinnerNumberModel(1, 1, 1_000_000, 1));
    private final JSpinner meSpinner = Inputs.whole(new SpinnerNumberModel(0, 0, IndustryCalculator.MAX_ME, 1));
    private final JSpinner teSpinner = Inputs.whole(new SpinnerNumberModel(0, 0, IndustryCalculator.MAX_TE, 2));
    private final JCheckBox inventionCheck = new JCheckBox("Include invention", true);
    private final JComboBox<BuildPlanner.Mode> buildCombo = new JComboBox<>(BuildPlanner.Mode.values());
    private final JComboBox<IndustryService.Stock> stockCombo = new JComboBox<>(IndustryService.Stock.values());
    private final JTextField systemField = new JTextField(12);
    private final JLabel systemLabel = new JLabel(" ");
    private final JComboBox<Structure> structureCombo =
            new JComboBox<>(Structure.BUILD_SITES.toArray(new Structure[0]));
    private final JButton rigsButton = new JButton("None fitted");
    private final JButton refineryButton = new JButton("Athanor, no rigs");
    private final Map<Structure, List<StructureRig>> fittedRigs = new EnumMap<>(Structure.class);
    private final JSpinner taxSpinner = percentSpinner(0);
    private final JLabel salesTaxLabel = new JLabel("-");
    private final JSpinner brokerSpinner = percentSpinner(1.5);
    private final JLabel sellerLabel = UiColors.mutedLabel(" ");
    private final JLabel ownedLabel = UiColors.mutedLabel(" ");
    private final JButton brokerResetButton = new JButton(Icons.REFRESH);
    private final JLabel hintLabel = new JLabel(" ");
    private final IndustryMaterialsTableModel materialsModel = new IndustryMaterialsTableModel();
    private final JTable materialsTable = new JTable(materialsModel);
    private final BuildOrBuyTableModel buildModel = new BuildOrBuyTableModel(this::chooseSource);
    private final JTable buildTable = new JTable(buildModel);
    private final ShoppingListTableModel shoppingModel = new ShoppingListTableModel();
    private final JTable shoppingTable = new JTable(shoppingModel);
    private final ChainTableModel chainModel = new ChainTableModel();
    private final ChainTable chainTable = new ChainTable(chainModel);
    private final JComboBox<BuildPlanner.Surplus> surplusCombo = new JComboBox<>(BuildPlanner.Surplus.values());
    private final JSpinner componentMeSpinner =
            Inputs.whole(new SpinnerNumberModel(DEFAULT_COMPONENT_ME, 0, IndustryCalculator.MAX_ME, 1));
    private final JSpinner componentTeSpinner =
            Inputs.whole(new SpinnerNumberModel(DEFAULT_COMPONENT_TE, 0, IndustryCalculator.MAX_TE, 2));
    private final Map<Integer, Boolean> buildChoices = new HashMap<>();
    private final DecryptorOptionsTableModel decryptorModel = new DecryptorOptionsTableModel();
    private final JTable decryptorTable = new JTable(decryptorModel);
    private final JPanel inventionPanel = new JPanel(new BorderLayout(0, 4));
    private final JPanel chainPanel = new JPanel(new BorderLayout(0, 4));
    private final TradeHubTableModel marketsModel = new TradeHubTableModel();
    private final JTable marketsTable = new JTable(marketsModel) {
        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component cell = super.prepareRenderer(renderer, row, column);
            boolean best = convertRowIndexToModel(row) == bestMarket;
            cell.setFont(best ? getFont().deriveFont(Font.BOLD) : getFont());
            return cell;
        }
    };
    private final JLabel marketsAdvice = new JLabel(" ");
    private final JPanel marketsPanel = new JPanel(new BorderLayout(0, 4));
    private final AtomicInteger marketsGeneration = new AtomicInteger();
    private final JTabbedPane productionTabs = new JTabbedPane();
    private final JButton multibuyButton = new JButton("Copy for Multibuy", Icons.CLIPBOARD);
    private final IndustryResultCard resultCard = new IndustryResultCard();
    private final Timer recalculation = new Timer(400, e -> calculate());
    private final AtomicInteger generation = new AtomicInteger();

    private BlueprintChoice blueprint;
    private IndustryService.Result result;
    private int shownOption;
    private int ownMe;
    private int ownTe;
    private Optional<BlueprintRow> owned = Optional.empty();
    private int calculatedRuns;
    private List<TradeHubService.Market> markets = List.of();
    private String marketsFor;
    private Instant marketsRead = Instant.EPOCH;
    private int bestMarket = -1;
    private boolean catalogLoading;
    private boolean loading;
    private boolean brokerFeeTyped;
    private Structure refinery = Structure.ATHANOR;

    public IndustryPanel(AppContext appContext) {
        this.appContext = appContext;
        characterCombo = new CharacterCombo(appContext.characterService);
        buildUi();
        postInit();
    }

    private static JSpinner percentSpinner(double value) {
        JSpinner spinner = Inputs.decimal(new SpinnerNumberModel(value, 0.0, 100.0, 0.1));
        ComboSizing.fix(spinner, 70);
        return spinner;
    }

    private void postInit() {
        recalculation.setRepeats(false);
        loading = true;
        try {
            SettingsDao settings = appContext.settingsDao;
            systemField.setText(settings.getOrDefault(SettingsDao.INDUSTRY_SYSTEM, "Jita"));
            settings.getEnum(SettingsDao.INDUSTRY_STRUCTURE, Structure.class)
                    .ifPresent(structureCombo::setSelectedItem);
            for (Structure structure : Structure.values()) {
                if (structure.rigSize() != null) {
                    fittedRigs.put(structure, StructureRigs.parse(
                            settings.getOrDefault(SettingsDao.INDUSTRY_RIGS + structure.name(), ""), structure));
                }
            }
            settings.getEnum(SettingsDao.INDUSTRY_REFINERY, Structure.class)
                    .filter(Structure.REACTION_SITES::contains)
                    .ifPresent(saved -> refinery = saved);
            settings.getEnum(SettingsDao.INDUSTRY_SURPLUS, BuildPlanner.Surplus.class)
                    .ifPresent(surplusCombo::setSelectedItem);
            settings.getEnum(SettingsDao.INDUSTRY_STOCK, IndustryService.Stock.class)
                    .ifPresent(stockCombo::setSelectedItem);
            taxSpinner.setValue(savedPercent(SettingsDao.INDUSTRY_FACILITY_TAX, 0));
            brokerFeeTyped = "true".equals(settings.getOrDefault(SettingsDao.INDUSTRY_BROKER_FEE_TYPED, ""));
            if (brokerFeeTyped) {
                brokerSpinner.setValue(savedPercent(SettingsDao.INDUSTRY_BROKER_FEE, 1.5));
            }
            buildCombo.setSelectedItem(settings.getEnum(SettingsDao.INDUSTRY_BUILD_COMPONENTS, BuildPlanner.Mode.class)
                    .orElse("false".equals(settings.getOrDefault(SettingsDao.INDUSTRY_BUILD_COMPONENTS, ""))
                            ? BuildPlanner.Mode.BUY : BuildPlanner.Mode.CHEAPER));
            componentMeSpinner.setValue(savedLevel(SettingsDao.INDUSTRY_COMPONENT_ME, DEFAULT_COMPONENT_ME,
                    IndustryCalculator.MAX_ME));
            componentTeSpinner.setValue(savedLevel(SettingsDao.INDUSTRY_COMPONENT_TE, DEFAULT_COMPONENT_TE,
                    IndustryCalculator.MAX_TE));
        } finally {
            loading = false;
        }
        updateStructureControls();

        chooseButton.addActionListener(e -> chooseBlueprint());
        characterCombo.addActionListener(e -> changed());
        meSpinner.addChangeListener(e -> {
            if (!loading) {
                ownMe = (Integer) meSpinner.getValue();
            }
        });
        teSpinner.addChangeListener(e -> {
            if (!loading) {
                ownTe = (Integer) teSpinner.getValue();
            }
        });
        for (JSpinner spinner : List.of(runsSpinner, meSpinner, teSpinner, taxSpinner, brokerSpinner,
                componentMeSpinner, componentTeSpinner)) {
            spinner.addChangeListener(e -> changed());
        }
        brokerSpinner.addChangeListener(e -> {
            if (!loading && !brokerFeeTyped) {
                typeBrokerFee(true);
            }
        });
        brokerResetButton.addActionListener(e -> {
            typeBrokerFee(false);
            changed();
        });
        brokerResetButton.setVisible(brokerFeeTyped);
        inventionCheck.addActionListener(e -> changed());
        buildCombo.addActionListener(e -> {
            buildChoices.clear();
            changed();
        });
        structureCombo.addActionListener(e -> {
            updateStructureControls();
            changed();
        });
        rigsButton.addActionListener(e -> chooseRigs());
        refineryButton.addActionListener(e -> chooseRefinery());
        SuggestionPopup.install(systemField,
                text -> appContext.industryCatalogService.suggestSystems(text, SYSTEM_SUGGESTIONS),
                SolarSystem::name, IndustryPanel::systemDetail);
        systemField.addActionListener(e -> changed());
        systemField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                changed();
            }
        });
        multibuyButton.addActionListener(e -> copyMultibuy());

        SortableTables.withColumnChooser(materialsTable, materialsModel, MATERIALS_KEY,
                appContext.tableColumnStateDao);
        ColumnCopySupport.install(materialsTable, materialsModel);
        SortableTables.withColumnChooser(buildTable, buildModel, BUILD_KEY, appContext.tableColumnStateDao);
        ColumnCopySupport.install(buildTable, buildModel);
        surplusCombo.addActionListener(e -> changed());
        stockCombo.addActionListener(e -> changed());
        TableRowSorter<ChainTableModel> chainSorter = SortableTables.withColumnChooser(chainTable, chainModel,
                CHAIN_KEY, appContext.tableColumnStateDao);
        for (int column = 0; column < chainModel.getColumnCount(); column++) {
            chainSorter.setSortable(column, false);
        }
        ColumnCopySupport.install(chainTable, chainModel);
        SortableTables.withColumnChooser(shoppingTable, shoppingModel, SHOPPING_KEY, appContext.tableColumnStateDao);
        ColumnCopySupport.install(shoppingTable, shoppingModel);
        SortableTables.withColumnChooser(marketsTable, marketsModel, MARKETS_KEY, appContext.tableColumnStateDao);
        ColumnCopySupport.install(marketsTable, marketsModel);
        decryptorTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        SortableTables.withColumnChooser(decryptorTable, decryptorModel, DECRYPTORS_KEY,
                appContext.tableColumnStateDao);
        decryptorTable.getSelectionModel().addListSelectionListener(e -> {
            int row = decryptorTable.getSelectedRow();
            if (e.getValueIsAdjusting() || row < 0 || result == null) {
                return;
            }
            int option = decryptorTable.convertRowIndexToModel(row);
            if (option != shownOption) {
                shownOption = option;
                showOption();
            }
        });
        reloadCharacters(true);
    }

    private static String systemDetail(SolarSystem system) {
        String security = String.format(Locale.US, "%.1f", system.roundedSecurity());
        return system.regionName() == null ? security : security + "  ·  " + system.regionName();
    }

    private int savedLevel(String key, int fallback, int max) {
        return Math.clamp(appContext.settingsDao.getInt(key, fallback), 0, max);
    }

    private double savedPercent(String key, double fallback) {
        return Math.clamp(appContext.settingsDao.getDouble(key, fallback), 0, 100);
    }

    @Override
    void onOpenedAtStart() {
        onShown();
    }

    @Override
    public void onShown() {
        reloadCharacters(false);
        loadCatalog();
    }

    @Override
    void onDataUpdated(boolean selected) {
    }

    @Override
    public void refreshCharacterFilter() {
        reloadCharacters(true);
        changed();
    }

    private void reloadCharacters(boolean selectIndustryCharacter) {
        loading = true;
        try {
            if (selectIndustryCharacter) {
                characterCombo.reload(appContext.characterService.characterFor(CharacterRole.INDUSTRY)
                        .map(EveCharacter::characterName).orElse(null));
            } else {
                characterCombo.reload(false);
            }
        } finally {
            loading = false;
        }
    }

    private void typeBrokerFee(boolean typed) {
        brokerFeeTyped = typed;
        appContext.settingsDao.set(SettingsDao.INDUSTRY_BROKER_FEE_TYPED, String.valueOf(typed));
        brokerResetButton.setVisible(typed);
    }

    private void loadCatalog() {
        if (catalogLoading) {
            return;
        }
        catalogLoading = true;
        chooseButton.setEnabled(false);
        boolean downloading = appContext.industryCatalogService.isStale();
        if (downloading) {
            hint("Downloading EVE's blueprint and solar system data (about 27 MB, once a month)...");
        }
        new SwingWorker<List<BlueprintChoice>, Void>() {
            @Override
            protected List<BlueprintChoice> doInBackground() {
                appContext.industryCatalogService.refreshIfStale();
                appContext.industryCatalogService.solarSystems();
                return appContext.industryCatalogService.manufacturingChoices();
            }

            @Override
            protected void done() {
                catalogLoading = false;
                chooseButton.setEnabled(true);
                try {
                    List<BlueprintChoice> choices = get();
                    if (downloading) {
                        oldDataNote().ifPresentOrElse(IndustryPanel.this::warn, () -> hint(" "));
                    }
                    if (blueprint == null) {
                        restoreBlueprint(choices);
                    }
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Failed to load the industry data", e);
                    warn("Couldn't download EVE's blueprint data - see the log. It is tried again when "
                            + "you open this tab.");
                }
            }
        }.execute();
    }

    private Optional<String> oldDataNote() {
        return appContext.industryCatalogService.oldDataFrom().map(from -> "EVE's newest blueprint data couldn't be "
                + "downloaded - using the one from " + DateUtil.format(from) + ".");
    }

    private void restoreBlueprint(List<BlueprintChoice> choices) {
        String saved = appContext.settingsDao.getOrDefault(SettingsDao.INDUSTRY_BLUEPRINT, "");
        choices.stream().filter(choice -> String.valueOf(choice.blueprintId()).equals(saved)).findFirst()
                .ifPresent(this::setBlueprint);
    }

    private void chooseBlueprint() {
        BlueprintChoice choice = new BlueprintChooserDialog(SwingUtilities.getWindowAncestor(this),
                appContext.industryCatalogService.manufacturingChoices()).choose();
        if (choice != null) {
            setBlueprint(choice);
            appContext.settingsDao.set(SettingsDao.INDUSTRY_BLUEPRINT, String.valueOf(choice.blueprintId()));
        }
    }

    private void setBlueprint(BlueprintChoice choice) {
        blueprint = choice;
        buildChoices.clear();
        blueprintLabel.setText(choice.productName());
        blueprintLabel.setIcon(null);
        appContext.itemIconService.loadBlueprintAsync(choice.blueprintId(), icon -> {
            if (blueprint == choice) {
                blueprintLabel.setIcon(icon);
            }
        });
        changed();
        loadOwned(choice);
    }

    private void loadOwned(BlueprintChoice choice) {
        owned = Optional.empty();
        ownedLabel.setText(" ");
        ownedLabel.setToolTipText(null);
        BackgroundLoader.load(() -> {
            List<BlueprintRow> rows = new ArrayList<>(appContext.blueprintService.getBlueprintRows());
            rows.addAll(appContext.corporationService.blueprintRows());
            return BlueprintService.best(choice.blueprintId(), rows);
        }, best -> {
            if (blueprint != choice) {
                return;
            }
            owned = best;
            best.ifPresent(row -> {
                ownMe = row.materialEfficiency();
                ownTe = row.timeEfficiency();
                changed();
            });
            showOwned();
        }, "your blueprints", failure -> ownedLabel.setText(" "));
    }

    private void showOwned() {
        if (owned.isEmpty()) {
            ownedLabel.setText(blueprint == null ? " "
                    : "Not among your blueprints or your corporations' - type its ME and TE");
            ownedLabel.setToolTipText(null);
            return;
        }
        BlueprintRow row = owned.get();
        String text = BlueprintService.ownedText(row);
        ownedLabel.setText(text);
        ownedLabel.setToolTipText("The best blueprint of yours or your corporations': " + text + ". It is in "
                + row.locationName() + (row.locationFlag() == null ? "" : ", " + row.locationFlag()));
    }

    private void chooseSource(int typeId, boolean build) {
        buildChoices.put(typeId, build);
        changed();
    }

    private void updateStructureControls() {
        boolean structure = structureCombo.getSelectedItem() != Structure.NPC_STATION;
        rigsButton.setEnabled(structure);
        taxSpinner.setEnabled(structure);
        showRigs(null);
    }

    private Structure structure() {
        return (Structure) structureCombo.getSelectedItem();
    }

    private List<StructureRig> rigs() {
        return fittedRigs.getOrDefault(structure(), List.of());
    }

    private void showRigs(List<StructureRig> forProduct) {
        Structure structure = structure();
        List<StructureRig> rigs = rigs();
        rigsButton.setText(structure.rigSize() == null ? "None in a station"
                : StructureRigsDialog.summary(rigs.size(), forProduct));
        String fitted = rigs.isEmpty() ? "No rigs are fitted"
                : "Fitted: " + rigs.stream().map(StructureRig::label).collect(Collectors.joining(", "));
        String used = forProduct == null || result == null || rigs.isEmpty() ? ""
                : forProduct.isEmpty() ? ". None of them counts for " + result.productName()
                : ". " + forProduct.size() + " count for " + result.productName() + ": " + forProduct.stream()
                .map(StructureRig::label).collect(Collectors.joining(", "));
        rigsButton.setToolTipText(structure.rigSize() == null ? "NPC stations have no rigs"
                : "The rigs of your " + structure + ", which count for the items they cover, the components you "
                + "build too. " + fitted + used + ". Click to change them");
        List<StructureRig> reactors = fittedRigs.getOrDefault(refinery, List.of());
        refineryButton.setText(refinery + ", " + (reactors.isEmpty() ? "no rigs"
                : reactors.size() == 1 ? "1 rig" : reactors.size() + " rigs"));
        refineryButton.setToolTipText("Where you run reactions when you build the chain from them, and its rigs. "
                + (reactors.isEmpty() ? "No rigs are fitted"
                : "Fitted: " + reactors.stream().map(StructureRig::label).collect(Collectors.joining(", ")))
                + ". Click to change them");
    }

    private IndustryCalculator.Security security() {
        SolarSystem system = result == null ? null : result.system();
        return system == null ? IndustryCalculator.Security.HIGH
                : IndustryCalculator.Security.of(system.roundedSecurity());
    }

    private void chooseRigs() {
        Structure structure = structure();
        StructureRigsDialog.choose(this, structure + " Rigs", List.of(structure), structure, fittedRigs,
                        security(), "A rig counts only for the items it covers, the components you build in the "
                                + "chain too. Rigs count 1.9 times in low-sec and 2.1 times in null-sec and "
                                + "wormholes; Thukker rigs are made for low-sec. You can't fit two of a kind, "
                                + "such as the T1 and the T2.")
                .ifPresent(choice -> {
                    fittedRigs.put(choice.structure(), choice.rigs());
                    appContext.settingsDao.set(SettingsDao.INDUSTRY_RIGS + choice.structure().name(),
                            StructureRigs.format(choice.rigs()));
                    showRigs(null);
                    changed();
                });
    }

    private void chooseRefinery() {
        StructureRigsDialog.choose(this, "Reactions", Structure.REACTION_SITES, refinery, fittedRigs, security(),
                        "Reactions run in low-sec and null-sec, in the system you build in. Reactor rigs count 1.1 "
                                + "times in null-sec and wormholes, and a Tatara takes 25% off the reaction time.")
                .ifPresent(choice -> {
                    refinery = choice.structure();
                    fittedRigs.put(choice.structure(), choice.rigs());
                    appContext.settingsDao.set(SettingsDao.INDUSTRY_REFINERY, refinery.name());
                    appContext.settingsDao.set(SettingsDao.INDUSTRY_RIGS + refinery.name(),
                            StructureRigs.format(choice.rigs()));
                    showRigs(null);
                    changed();
                });
    }

    private void changed() {
        if (!loading) {
            recalculation.restart();
        }
    }

    private IndustryService.Settings settings() {
        EveCharacter character = characterCombo.selectedCharacter();
        Long characterId = character == null ? null : character.characterId();
        return new IndustryService.Settings(blueprint.blueprintId(), characterId, (Integer) runsSpinner.getValue(),
                ownMe, ownTe, inventionCheck.isSelected(), systemField.getText(), structure(), rigs(), refinery,
                fittedRigs.getOrDefault(refinery, List.of()),
                percent(taxSpinner), brokerFeeTyped ? percent(brokerSpinner) : null, buildMode(),
                (Integer) componentMeSpinner.getValue(), (Integer) componentTeSpinner.getValue(),
                Map.copyOf(buildChoices), (BuildPlanner.Surplus) surplusCombo.getSelectedItem(),
                (IndustryService.Stock) stockCombo.getSelectedItem());
    }

    IndustryService.Settings rankingSettings() {
        EveCharacter character = characterCombo.selectedCharacter();
        return new IndustryService.Settings(0, character == null ? null : character.characterId(), 1, 0, 0, false,
                systemField.getText(), structure(), rigs(), refinery, fittedRigs.getOrDefault(refinery, List.of()),
                percent(taxSpinner), brokerFeeTyped ? percent(brokerSpinner) : null, buildMode(),
                (Integer) componentMeSpinner.getValue(), (Integer) componentTeSpinner.getValue(), Map.of(),
                (BuildPlanner.Surplus) surplusCombo.getSelectedItem(), IndustryService.Stock.NONE);
    }

    void open(int blueprintTypeId, boolean invention, int me, int te) {
        appContext.industryCatalogService.manufacturingChoices().stream()
                .filter(choice -> choice.blueprintId() == blueprintTypeId)
                .findFirst()
                .ifPresent(choice -> {
                    loading = true;
                    try {
                        inventionCheck.setSelected(invention);
                        ownMe = me;
                        ownTe = te;
                    } finally {
                        loading = false;
                    }
                    setBlueprint(choice);
                    appContext.settingsDao.set(SettingsDao.INDUSTRY_BLUEPRINT, String.valueOf(choice.blueprintId()));
                });
    }

    private BuildPlanner.Mode buildMode() {
        return (BuildPlanner.Mode) buildCombo.getSelectedItem();
    }

    private static double percent(JSpinner spinner) {
        return ((Number) spinner.getValue()).doubleValue() / 100;
    }

    private void saveSettings() {
        SettingsDao settings = appContext.settingsDao;
        settings.set(SettingsDao.INDUSTRY_SYSTEM, systemField.getText().strip());
        settings.set(SettingsDao.INDUSTRY_STRUCTURE, ((Structure) structureCombo.getSelectedItem()).name());
        settings.set(SettingsDao.INDUSTRY_FACILITY_TAX, String.valueOf(taxSpinner.getValue()));
        settings.set(SettingsDao.INDUSTRY_BROKER_FEE, String.valueOf(brokerSpinner.getValue()));
        settings.set(SettingsDao.INDUSTRY_BUILD_COMPONENTS, buildMode().name());
        settings.set(SettingsDao.INDUSTRY_COMPONENT_ME, String.valueOf(componentMeSpinner.getValue()));
        settings.set(SettingsDao.INDUSTRY_COMPONENT_TE, String.valueOf(componentTeSpinner.getValue()));
        settings.set(SettingsDao.INDUSTRY_SURPLUS, ((BuildPlanner.Surplus) surplusCombo.getSelectedItem()).name());
        settings.set(SettingsDao.INDUSTRY_STOCK, ((IndustryService.Stock) stockCombo.getSelectedItem()).name());
    }

    private void calculate() {
        saveSettings();
        if (blueprint == null) {
            return;
        }
        IndustryService.Settings settings = settings();
        hint("Calculating...");
        BackgroundLoader.load(generation, () -> appContext.industryService.calculate(settings), calculated -> {
            calculatedRuns = settings.runs();
            showResult(calculated);
        }, "the industry job", failure -> warn("Couldn't calculate: " + failure.getMessage()));
    }

    private void showResult(IndustryService.Result calculated) {
        result = calculated;
        shownOption = calculated.bestIndex();
        showRigs(calculated.productRigs());
        SolarSystem system = calculated.system();
        systemLabel.setText(system == null ? "System not found, cost index 0"
                : String.format(Locale.US, "%.1f  ·  cost index %.2f%%", system.roundedSecurity(),
                calculated.manufacturingIndex() * 100));
        List<String> notes = new ArrayList<>();
        IndustryService.SkillEffects skills = calculated.skills();
        if (skills.assumed()) {
            notes.add("Skills are assumed at level IV - run Update > Skills for this character's real skills.");
        }
        String missing = missingSkills(skills.canBuild(), skills.canInvent());
        if (missing != null) {
            notes.add(missing);
        }
        if (calculated.productPrice() <= 0) {
            notes.add("No market price for the product.");
        }
        if (calculated.invented() && owned.isPresent()) {
            notes.add(owned.get().ownerName() + " already has this blueprint - clear Include invention to build "
                    + "from it.");
        }
        if (buildMode() != BuildPlanner.Mode.BUY && !calculated.reactionsAllowed()) {
            notes.add("Reactions need low-sec or null-sec, so their products are bought.");
        }
        oldDataNote().ifPresent(notes::add);
        if (notes.isEmpty()) {
            hint(" ");
        } else {
            warn(String.join("  ", notes));
        }
        showSelling(calculated);
        showOwned();
        showInventionTab(calculated.invented());
        inventionCheck.setEnabled(calculated.inventable());
        decryptorModel.setRows(calculated.invented() ? calculated.options() : List.of());
        TableStyler.packColumns(decryptorTable);
        if (calculated.invented()) {
            int row = decryptorTable.convertRowIndexToView(shownOption);
            decryptorTable.setRowSelectionInterval(row, row);
        }
        showOption();
    }

    private void showSelling(IndustryService.Result calculated) {
        SellingFees selling = calculated.selling();
        SellingFees inJita = calculated.hubFees().get(TradeHub.JITA);
        String seller = selling.characterName() == null ? "skills at level IV" : selling.characterName();
        salesTaxLabel.setText(String.format(Locale.US, "%.2f%%", selling.salesTax() * 100));
        sellerLabel.setText(seller);
        brokerResetButton.setToolTipText(String.format(Locale.US, "Use %s's broker fee in Jita 4-4 again: %.2f%%",
                seller, inJita.brokerFee() * 100));
        if (!brokerFeeTyped) {
            loading = true;
            try {
                brokerSpinner.setValue(Math.round(selling.brokerFee() * 100_000) / 1_000.0);
            } finally {
                loading = false;
            }
        }
    }

    private void showInventionTab(boolean shown) {
        int index = productionTabs.indexOfComponent(inventionPanel);
        if (shown && index < 0) {
            productionTabs.insertTab("Invention", null, inventionPanel, "Click a decryptor to see its materials and "
                    + "numbers. The most profitable one is chosen for you.",
                    productionTabs.indexOfComponent(marketsPanel));
        } else if (!shown && index >= 0) {
            productionTabs.removeTabAt(index);
        }
    }

    private void showOption() {
        IndustryService.Option option = result.options().get(shownOption);
        Plan plan = option.plan();
        List<IndustryMaterialsTableModel.Row> rows = new ArrayList<>();
        for (MaterialLine line : plan.materials()) {
            String source = plan.component(line.typeId()).map(component -> component.built() ? "Build" : "Buy")
                    .orElse("");
            rows.add(new IndustryMaterialsTableModel.Row(line.typeId(), name(line.typeId()), line.quantity(),
                    line.unitPrice(), line.total(), source));
        }
        materialsModel.setRows(rows);
        TableStyler.packColumns(materialsTable);
        Plan stocked = option.stocked();
        buildModel.setRows(stocked.components().stream()
                .map(component -> new BuildOrBuyTableModel.Row(component.typeId(), name(component.typeId()),
                        component.reaction(), component.needed(), component.fromStock(), component.runs(),
                        component.surplus(), component.marketPrice(), component.buildPrice(), component.built(),
                        component.time()))
                .toList());
        TableStyler.packColumns(buildTable);
        shoppingModel.setRows(stocked.shopping().stream()
                .map(purchase -> new ShoppingListTableModel.Row(purchase.typeId(), name(purchase.typeId()),
                        purchase.needed(), purchase.inStock(), purchase.unitPrice()))
                .toList());
        TableStyler.packColumns(shoppingTable);
        showChain(option);
        showEfficiency(option.invention());
        resultCard.show(result, option);
        if (productionTabs.getSelectedComponent() == marketsPanel) {
            loadMarkets();
        }
    }

    private void loadMarkets() {
        if (result == null) {
            marketsAdvice.setText("Choose a blueprint to see where its product sells best.");
            return;
        }
        int typeId = result.productId();
        Long systemId = result.system() == null ? null : result.system().systemId();
        String key = marketsKey();
        if (key.equals(marketsFor) && marketsRead.plus(TradeHubService.ORDERS_MAX_AGE).isAfter(Instant.now())) {
            showMarkets();
            return;
        }
        marketsAdvice.setText("Reading the markets of Jita, Amarr, Dodixie, Hek and Rens...");
        BackgroundLoader.load(marketsGeneration, () -> appContext.tradeHubService.markets(typeId, systemId),
                read -> {
                    markets = read;
                    marketsFor = key;
                    marketsRead = Instant.now();
                    showMarkets();
                }, "the trade hub markets",
                failure -> marketsAdvice.setText("Couldn't read the markets of the trade hubs - see the log."));
    }

    private String marketsKey() {
        return result.productId() + ":" + (result.system() == null ? null : result.system().systemId());
    }

    private void showMarkets() {
        if (result == null || !marketsKey().equals(marketsFor)) {
            return;
        }
        IndustryService.Option option = result.options().get(shownOption);
        long units = option.manufacturing().units();
        List<TradeHubService.Row> rows = TradeHubService.rows(markets, units, option.totalCost(), result.hubFees());
        Optional<TradeHubService.Best> best = TradeHubService.best(rows);
        bestMarket = best.map(chosen -> rows.indexOf(chosen.row())).orElse(-1);
        marketsModel.setRows(rows);
        TableStyler.packColumns(marketsTable);
        marketsAdvice.setText(TradeHubTableModel.advice(rows, best, units, result.productName()));
    }

    private void showChain(IndustryService.Option option) {
        Plan stocked = option.stocked();
        Map<Integer, Integer> stepOf = new HashMap<>();
        int number = 2;
        for (BuildPlanner.Step step : stocked.steps()) {
            for (BuildPlanner.Component job : step.jobs()) {
                stepOf.put(job.typeId(), number);
            }
            number++;
        }
        Map<Integer, BuildPlanner.Purchase> bought = stocked.shopping().stream()
                .collect(Collectors.toMap(BuildPlanner.Purchase::typeId, purchase -> purchase, (a, b) -> a));
        Function<List<TypeQuantity>, List<ChainTableModel.Input>> inputs = materials -> materials.stream()
                .map(material -> new ChainTableModel.Input(material.typeId(), name(material.typeId()),
                        material.quantity(), ChainTableModel.source(stepOf.get(material.typeId()),
                        bought.get(material.typeId()), stocked.component(material.typeId()).orElse(null))))
                .toList();
        List<ChainTableModel.Job> jobs = new ArrayList<>();
        number = 2;
        for (BuildPlanner.Step step : stocked.steps()) {
            String label = String.format(Locale.US, "Step %d · %s", number++,
                    PlanTableModel.formatDuration(step.time()));
            for (BuildPlanner.Component job : step.jobs()) {
                jobs.add(new ChainTableModel.Job(label, job.typeId(), name(job.typeId()),
                        job.reaction() ? "Reaction" : "Manufacturing", job.runs(), job.produced(), job.needed(),
                        job.fromStock(), job.surplus(), job.time(), inputs.apply(job.inputs())));
            }
        }
        IndustryCalculator.Manufacturing main = option.manufacturing();
        jobs.add(new ChainTableModel.Job(String.format(Locale.US, "Step %d · final", number), result.productId(),
                result.productName(), "Manufacturing", calculatedRuns, main.units(), main.units(), 0, 0, main.time(),
                inputs.apply(option.plan().materials().stream()
                        .map(line -> new TypeQuantity(line.typeId(), line.quantity())).toList())));
        chainModel.setJobs(jobs);
        TableStyler.packColumns(chainTable);
        long toBuy = stocked.shopping().stream().filter(purchase -> purchase.toBuy() > 0).count();
        String first = toBuy == 0 ? "Step 1: nothing to buy, your stock covers it."
                : "Step 1: buy the " + items(toBuy) + " of the Shopping list.";
        productionTabs.setToolTipTextAt(productionTabs.indexOfComponent(chainPanel),
                first + " Then run the steps in order - the jobs of one step run side by side.");
    }

    private String name(int typeId) {
        return result.names().getOrDefault(typeId, "Type #" + typeId);
    }

    private void showEfficiency(Invention invention) {
        loading = true;
        try {
            meSpinner.setValue(invention == null ? ownMe : invention.me());
            teSpinner.setValue(invention == null ? ownTe : invention.te());
        } finally {
            loading = false;
        }
        String tip = invention == null ? null : String.format(Locale.US,
                "The invented copy has ME %d and TE %d, plus the decryptor's bonus. Clear Include invention to "
                        + "set your own.", IndustryCalculator.INVENTED_BASE_ME, IndustryCalculator.INVENTED_BASE_TE);
        for (JSpinner spinner : List.of(meSpinner, teSpinner)) {
            spinner.setEnabled(invention == null);
            spinner.setToolTipText(tip);
        }
    }

    private void copyMultibuy() {
        StringBuilder text = new StringBuilder();
        int copied = 0;
        for (ShoppingListTableModel.Row row : shoppingModel.rows()) {
            if (row.toBuy() > 0) {
                text.append(row.name()).append('\t').append(row.toBuy()).append('\n');
                copied++;
            }
        }
        if (copied == 0) {
            hint("Nothing left to buy - your stock covers the whole shopping list.");
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.toString()), null);
        hint("Copied " + items(copied) + " of the shopping list - paste them into Multibuy in EVE.");
    }

    private static String items(long count) {
        return count == 1 ? "1 item" : count + " items";
    }

    private void buildUi() {
        setLayout(new BorderLayout());
        blueprintLabel.setFont(blueprintLabel.getFont().deriveFont(Font.BOLD,
                blueprintLabel.getFont().getSize2D() + 2f));
        blueprintLabel.putClientProperty("html.disable", Boolean.TRUE);
        blueprintLabel.setIconTextGap(10);
        ComboSizing.fix(runsSpinner, 90);
        inventionCheck.setOpaque(false);
        inventionCheck.setToolTipText("For Tech II blueprints: count the cost of inventing the blueprint copies");
        buildCombo.setToolTipText("Buy the components, make those that cost less to build than to buy, or build the "
                + "whole chain from the reactions to the finished item. Change any of them in the Build or buy tab");
        componentMeSpinner.setToolTipText("The ME of your component blueprints");
        componentTeSpinner.setToolTipText("The TE of your component blueprints");
        stockCombo.setToolTipText("Leave out what your characters already have: their assets as of the last update, "
                + "in the build system or anywhere. The Shopping list, Chain and To spend count it; the profit "
                + "doesn't, as those items are worth their price too");
        surplusCombo.setToolTipText("What happens to what a job makes beyond what you need, such as most of a "
                + "reaction's output");
        multibuyButton.setToolTipText("Copies the shopping list: everything you need to buy");
        systemLabel.setToolTipText("The system's security status and manufacturing cost index");
        for (JButton button : List.of(rigsButton, refineryButton)) {
            button.setHorizontalAlignment(JButton.LEFT);
            ComboSizing.fix(button, RIG_BUTTON_WIDTH);
        }
        characterCombo.setToolTipText("Whose skills build and invent it. Choose your industry character in "
                + "Characters");
        salesTaxLabel.setToolTipText("Your selling character's sales tax: 7.5% less 11% for each level of "
                + "Accounting");
        brokerSpinner.setToolTipText("Your selling character's broker fee in Jita 4-4: 3% less 0.3% for each level "
                + "of Broker Relations, and less with standings with the Caldari Navy and the Caldari State. Type "
                + "another for where you sell, such as a player structure");
        sellerLabel.setToolTipText("Your selling character, chosen in Characters. Its sales tax and broker fee "
                + "count here and in the Markets tab");
        sellerLabel.putClientProperty("html.disable", Boolean.TRUE);
        brokerResetButton.putClientProperty("JButton.buttonType", "toolBarButton");
        brokerResetButton.setMargin(new Insets(0, 2, 0, 2));
        brokerResetButton.setFocusable(false);

        JPanel blueprintHeader = new JPanel(new BorderLayout(12, 0));
        blueprintHeader.setOpaque(false);
        blueprintHeader.add(blueprintLabel, BorderLayout.CENTER);
        JPanel chooseHolder = new JPanel(new GridBagLayout());
        chooseHolder.setOpaque(false);
        chooseHolder.add(chooseButton);
        blueprintHeader.add(chooseHolder, BorderLayout.EAST);
        ComboSizing.input(meSpinner);
        ComboSizing.input(teSpinner);
        JPanel runsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        runsRow.setOpaque(false);
        runsRow.add(runsSpinner);
        runsRow.add(Box.createHorizontalStrut(14));
        runsRow.add(UiColors.mutedLabel("ME"));
        runsRow.add(Box.createHorizontalStrut(8));
        runsRow.add(meSpinner);
        runsRow.add(Box.createHorizontalStrut(14));
        runsRow.add(UiColors.mutedLabel("TE"));
        runsRow.add(Box.createHorizontalStrut(8));
        runsRow.add(teSpinner);

        JPanel form = new JPanel(new GridBagLayout());
        int row = 0;
        place(form, blueprintHeader, 0, row++, 4);
        field(form, "Character", characterCombo, 0, row++, 3);
        place(form, UiColors.mutedLabel("Runs"), 0, row, 1);
        place(form, runsRow, 1, row++, 3);
        ownedLabel.putClientProperty("html.disable", Boolean.TRUE);
        JPanel ownedRow = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(0, super.getPreferredSize().height);
            }
        };
        ownedRow.setOpaque(false);
        ownedRow.add(ownedLabel, BorderLayout.CENTER);
        place(form, ownedRow, 1, row++, 3);
        place(form, inventionCheck, 0, row++, 4);
        field(form, "Components", buildCombo, 0, row++, 3);
        field(form, "Stock", stockCombo, 0, row, 3);

        JPanel facility = new JPanel(new GridBagLayout());
        row = 0;
        field(facility, "System", systemField, 0, row++, 1);
        GridBagConstraints underSystem = new GridBagConstraints();
        underSystem.gridx = 1;
        underSystem.gridy = row++;
        underSystem.anchor = GridBagConstraints.WEST;
        underSystem.insets = new Insets(0, 2, 4, 10);
        facility.add(systemLabel, underSystem);
        field(facility, "Built in", structureCombo, 0, row++, 1);
        field(facility, "Facility tax %", taxSpinner, 0, row++, 1);
        field(facility, "Rigs", rigsButton, 0, row++, 1);
        field(facility, "Reactions in", refineryButton, 0, row++, 1);
        place(facility, heading("Selling", sellerLabel, brokerResetButton), 0, row++, 2);
        JPanel sellingRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        sellingRow.setOpaque(false);
        sellingRow.add(brokerSpinner);
        sellingRow.add(Box.createHorizontalStrut(14));
        sellingRow.add(UiColors.mutedLabel("Sales tax"));
        sellingRow.add(Box.createHorizontalStrut(8));
        sellingRow.add(salesTaxLabel);
        place(facility, UiColors.mutedLabel("Broker fee %"), 0, row, 1);
        place(facility, sellingRow, 1, row, 1);

        JPanel blueprintSection = new KeepsItsSize(new BorderLayout());
        blueprintSection.add(section("Blueprint", form), BorderLayout.CENTER);
        JPanel facilitySection = new KeepsItsSize(new BorderLayout());
        facilitySection.add(section("Facility", facility), BorderLayout.CENTER);
        JPanel resultSection = new JPanel(new BorderLayout(0, 6));
        resultSection.add(bold(new JLabel("Result")), BorderLayout.NORTH);
        resultSection.add(resultCard.component(), BorderLayout.CENTER);

        JPanel cards = new JPanel(new GridBagLayout());
        cards.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        column(cards, blueprintSection, 0, 0);
        column(cards, facilitySection, 1, 0);
        column(cards, resultSection, 2, 1);

        hintLabel.setBorder(BorderFactory.createEmptyBorder(8, 10, 2, 8));
        hintLabel.setIconTextGap(8);
        JPanel top = new JPanel(new BorderLayout());
        top.add(cards, BorderLayout.CENTER);
        top.add(hintLabel, BorderLayout.SOUTH);

        JPanel buildHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        buildHeader.add(UiColors.mutedLabel("Component blueprints"));
        buildHeader.add(UiColors.mutedLabel("ME"));
        ComboSizing.input(componentMeSpinner);
        buildHeader.add(componentMeSpinner);
        buildHeader.add(UiColors.mutedLabel("TE"));
        ComboSizing.input(componentTeSpinner);
        buildHeader.add(componentTeSpinner);
        buildHeader.add(UiColors.mutedLabel("   Surplus"));
        ComboSizing.options(surplusCombo);
        buildHeader.add(surplusCombo);
        JPanel buildPanel = new JPanel(new BorderLayout(0, 4));
        buildPanel.add(buildHeader, BorderLayout.NORTH);
        buildPanel.add(new JScrollPane(buildTable), BorderLayout.CENTER);
        JPanel shoppingHeader = new JPanel(new BorderLayout());
        shoppingHeader.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 2));
        shoppingHeader.add(multibuyButton, BorderLayout.EAST);
        JPanel shoppingPanel = new JPanel(new BorderLayout(0, 4));
        shoppingPanel.add(shoppingHeader, BorderLayout.NORTH);
        shoppingPanel.add(new JScrollPane(shoppingTable), BorderLayout.CENTER);
        inventionPanel.add(new JScrollPane(decryptorTable), BorderLayout.CENTER);
        productionTabs.addTab("Materials", null, new JScrollPane(materialsTable), "What the final job uses, with "
                + "the price you pay for each and whether you build it or buy it");
        productionTabs.addTab("Build or buy", null, buildPanel, "Every item you could make, with its market price "
                + "and build cost. Tick Build to make an item yourself.");
        JButton expandAll = new JButton("Expand all", Icons.DROPDOWN);
        expandAll.setToolTipText("Show what every job uses");
        expandAll.addActionListener(e -> chainTable.setAllExpanded(true));
        JButton collapseAll = new JButton("Collapse all", Icons.EXPAND);
        collapseAll.setToolTipText("Show only the jobs");
        collapseAll.addActionListener(e -> chainTable.setAllExpanded(false));
        JPanel chainHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        chainHeader.add(expandAll);
        chainHeader.add(collapseAll);
        chainHeader.add(UiColors.mutedLabel("Click the arrow, or double-click a job, to see what it uses"));
        chainPanel.add(chainHeader, BorderLayout.NORTH);
        chainPanel.add(new JScrollPane(chainTable), BorderLayout.CENTER);
        productionTabs.addTab("Chain", null, chainPanel, "The order to build in: buy the Shopping list, then run "
                + "the steps in order - the jobs of one step run side by side.");
        marketsAdvice.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));
        marketsAdvice.putClientProperty("html.disable", Boolean.TRUE);
        marketsPanel.add(marketsAdvice, BorderLayout.NORTH);
        marketsPanel.add(new JScrollPane(marketsTable), BorderLayout.CENTER);
        productionTabs.addTab("Shopping list", null, shoppingPanel, "Everything you still need to buy. In Stock is "
                + "what your characters already have - choose it in Stock.");
        productionTabs.addTab("Markets", null, marketsPanel, "What it sells for in Jita, Amarr, Dodixie, Hek and "
                + "Rens, and where selling what you build pays most. Read from EVE every 5 minutes.");
        productionTabs.addChangeListener(e -> {
            if (productionTabs.getSelectedComponent() == marketsPanel) {
                loadMarkets();
            }
        });
        JPanel production = new JPanel(new BorderLayout());
        production.setBorder(BorderFactory.createEmptyBorder(2, 8, 8, 8));
        production.add(productionTabs, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(production, BorderLayout.CENTER);
    }

    static String missingSkills(boolean canBuild, boolean canInvent) {
        if (!canBuild && !canInvent) {
            return "This character lacks skills needed to build it and to invent it.";
        }
        if (!canBuild) {
            return "This character lacks a skill needed to build it.";
        }
        return canInvent ? null : "This character lacks a skill needed to invent it.";
    }

    private void hint(String text) {
        hintLabel.setIcon(null);
        hintLabel.setText(text);
    }

    private void warn(String text) {
        hintLabel.setIcon(Icons.WARNING);
        hintLabel.setText(text);
    }

    private static JPanel heading(String title, JComponent... after) {
        JPanel heading = new JPanel();
        heading.setLayout(new BoxLayout(heading, BoxLayout.X_AXIS));
        heading.setOpaque(false);
        heading.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0),
                        BorderFactory.createMatteBorder(1, 0, 0, 0, IndustryResultCard.faintLine())),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        heading.add(bold(new JLabel(title)));
        for (JComponent component : after) {
            heading.add(Box.createHorizontalStrut(8));
            heading.add(component);
        }
        heading.add(Box.createHorizontalGlue());
        return heading;
    }

    private static JLabel bold(JLabel label) {
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        return label;
    }

    private static JPanel section(String title, JPanel form) {
        form.setOpaque(false);
        GridBagConstraints rest = new GridBagConstraints();
        rest.gridx = 99;
        rest.gridy = 0;
        rest.weightx = 1;
        form.add(Box.createHorizontalGlue(), rest);
        CardPanel card = new CardPanel(new BorderLayout());
        card.add(form, BorderLayout.NORTH);
        JPanel section = new JPanel(new BorderLayout(0, 6));
        section.add(bold(new JLabel(title)), BorderLayout.NORTH);
        section.add(card, BorderLayout.CENTER);
        return section;
    }

    private static void column(JPanel cards, JComponent content, int column, double weight) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.weightx = weight;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(0, 0, 0, weight > 0 ? 0 : 14);
        cards.add(content, c);
    }

    private static final class KeepsItsSize extends JPanel {

        KeepsItsSize(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }
    }

    private static void field(JPanel form, String label, JComponent component, int column, int row, int width) {
        if (!component.isPreferredSizeSet()) {
            if (component instanceof JComboBox<?> combo) {
                ComboSizing.options(combo);
            } else if (component instanceof JSpinner || component instanceof JTextField) {
                ComboSizing.input(component);
            }
        }
        place(form, UiColors.mutedLabel(label), column, row, 1);
        place(form, component, column + 1, row, width);
    }

    private static void place(JPanel form, JComponent component, int column, int row, int width) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.gridwidth = width;
        c.anchor = GridBagConstraints.WEST;
        c.fill = fillsItsCell(component) ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        c.insets = new Insets(4, 0, 4, 10);
        form.add(component, c);
    }

    private static boolean fillsItsCell(JComponent component) {
        return component instanceof JComboBox || component instanceof JTextField || component instanceof JPanel;
    }
}
