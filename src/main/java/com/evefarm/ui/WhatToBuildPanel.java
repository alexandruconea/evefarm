package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.TechLevel;
import com.evefarm.service.BuildRankingService;
import com.evefarm.service.BuildRankingService.Ranked;
import com.evefarm.service.IndustryService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class WhatToBuildPanel extends TabPanel {

    private static final String KEY = "whatToBuild";
    private static final String ALL_CATEGORIES = "All categories";
    private static final int SOLD_PER_DAY_READS = 200;
    private static final String[] SCOPES = {"Yours and your corporations'", "All in EVE"};

    private final AppContext appContext;
    private final Supplier<IndustryService.Settings> calculatorSettings;
    private final WhatToBuildTableModel model = new WhatToBuildTableModel();
    private final JTable table = new JTable();
    private final JComboBox<String> scopeCombo = new JComboBox<>(SCOPES);
    private final Map<TechLevel, JCheckBox> techBoxes = new EnumMap<>(TechLevel.class);
    private final JComboBox<String> categoryCombo = new JComboBox<>(new String[]{ALL_CATEGORIES});
    private final JLabel status = UiColors.mutedLabel(" ");
    private final JLabel assumptions = UiColors.mutedLabel("Blueprints you don't have count as T1 originals "
            + "researched to ME 10 and TE 20, T2 and T3 copies invented with the best decryptor, and other copies "
            + "without their own price.");
    private final JProgressBar progress = new JProgressBar();
    private final JButton rankButton = new JButton("Rank Again", Icons.REFRESH);
    private final AtomicInteger generation = new AtomicInteger();
    private final AtomicInteger soldGeneration = new AtomicInteger();
    private final DataTablePanelSupport<Ranked> support;
    private final Map<Boolean, List<Ranked>> computed = new HashMap<>();
    private final Map<Boolean, String> summaries = new HashMap<>();
    private final Map<Integer, Double> soldPerDay = new ConcurrentHashMap<>();
    private volatile boolean everything;
    private volatile Set<TechLevel> techLevels = EnumSet.allOf(TechLevel.class);
    private volatile String category;
    private boolean ranking;
    private boolean filling;

    WhatToBuildPanel(AppContext appContext, Supplier<IndustryService.Settings> calculatorSettings,
                     Consumer<Ranked> openInCalculator) {
        super(new BorderLayout());
        this.appContext = appContext;
        this.calculatorSettings = calculatorSettings;
        loadChoices();

        scopeCombo.setToolTipText("Rank only the blueprints you and your corporations have, or every blueprint in "
                + "EVE. Those you don't have count as researched originals, invented copies or copies whose own "
                + "price isn't counted");
        ComboSizing.options(scopeCombo);
        JPanel tech = WrapFlowLayout.group(UiColors.mutedLabel("Tech"));
        techBoxes.forEach((level, box) -> {
            box.setToolTipText("Show " + level.label() + " items");
            box.addActionListener(e -> filterChanged());
            tech.add(box);
        });
        tech.add(Box.createHorizontalStrut(6));
        categoryCombo.setToolTipText("Show only one category of products, such as Ship or Charge");
        ComboSizing.fix(categoryCombo, 170);
        JPanel choices = new JPanel(new WrapFlowLayout(0, 6));
        choices.add(WrapFlowLayout.group(UiColors.mutedLabel("Blueprints"), scopeCombo,
                Box.createHorizontalStrut(6)));
        choices.add(tech);
        choices.add(WrapFlowLayout.group(UiColors.mutedLabel("Category"), categoryCombo));
        scopeCombo.addActionListener(e -> scopeChanged());
        categoryCombo.addActionListener(e -> {
            if (!filling) {
                filterChanged();
            }
        });

        status.putClientProperty("html.disable", Boolean.TRUE);
        progress.setVisible(false);
        progress.setStringPainted(true);
        rankButton.setToolTipText("Work out the blueprints again, with the Calculator's settings and today's prices");
        rankButton.addActionListener(e -> rank());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        actions.add(progress);
        actions.add(rankButton);
        JPanel controls = new JPanel(new BorderLayout());
        controls.add(choices, BorderLayout.CENTER);
        controls.add(actions, BorderLayout.EAST);
        JPanel lines = new JPanel(new GridLayout(0, 1, 0, 2));
        lines.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        lines.add(status);
        lines.add(assumptions);
        assumptions.setVisible(everything);
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(2, 6, 0, 12));
        header.add(controls, BorderLayout.NORTH);
        header.add(lines, BorderLayout.SOUTH);

        JPanel filterBarContainer = new JPanel();
        JLabel countLabel = new JLabel("0 blueprints");
        JPanel body = new JPanel();
        FilteredTable.layOut(body, filterBarContainer, new JScrollPane(table), countLabel);
        support = new DataTablePanelSupport<>(appContext, KEY, model, table, filterBarContainer, countLabel,
                "blueprints", this::shownRows);
        support.init();
        table.setToolTipText("Double-click a blueprint to open it in the Calculator");
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && row >= 0) {
                    openInCalculator.accept(model.rowAt(table.convertRowIndexToModel(row)));
                }
            }
        });

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
    }

    private void loadChoices() {
        SettingsDao settings = appContext.settingsDao;
        everything = "all".equals(settings.getOrDefault(SettingsDao.WHAT_TO_BUILD_SCOPE, ""));
        scopeCombo.setSelectedIndex(everything ? 1 : 0);
        String saved = settings.getOrDefault(SettingsDao.WHAT_TO_BUILD_TECH, "");
        Set<TechLevel> levels = saved.isBlank() ? EnumSet.allOf(TechLevel.class) : Arrays.stream(saved.split(","))
                .map(String::strip)
                .flatMap(name -> Arrays.stream(TechLevel.values()).filter(level -> level.name().equals(name)))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TechLevel.class)));
        for (TechLevel level : TechLevel.values()) {
            techBoxes.put(level, new JCheckBox(level.label(), levels.contains(level)));
        }
        techLevels = levels;
        String savedCategory = settings.getOrDefault(SettingsDao.WHAT_TO_BUILD_CATEGORY, "");
        category = savedCategory.isBlank() ? null : savedCategory;
        if (category != null) {
            categoryCombo.addItem(category);
            categoryCombo.setSelectedItem(category);
        }
    }

    private List<Ranked> shownRows() {
        return BuildRankingService.filtered(computed.getOrDefault(everything, List.of()), techLevels, category)
                .stream().map(row -> row.withSoldPerDay(soldPerDay.get(row.productId()))).toList();
    }

    @Override
    void onOpenedAtStart() {
        onShown();
    }

    @Override
    void onShown() {
        if (!computed.containsKey(everything) && !ranking) {
            rank();
        }
    }

    @Override
    void refreshCharacterFilter() {
        if (!computed.isEmpty() && !ranking) {
            computed.clear();
            status.setText("Your characters changed - click Rank Again to rank with the new ones.");
        }
    }

    private void scopeChanged() {
        everything = scopeCombo.getSelectedIndex() == 1;
        assumptions.setVisible(everything);
        appContext.settingsDao.set(SettingsDao.WHAT_TO_BUILD_SCOPE, everything ? "all" : "mine");
        if (computed.containsKey(everything)) {
            showRanking();
        } else if (!ranking) {
            rank();
        }
    }

    private void filterChanged() {
        Set<TechLevel> levels = EnumSet.noneOf(TechLevel.class);
        techBoxes.forEach((level, box) -> {
            if (box.isSelected()) {
                levels.add(level);
            }
        });
        techLevels = levels;
        Object selected = categoryCombo.getSelectedItem();
        category = selected == null || ALL_CATEGORIES.equals(selected) ? null : selected.toString();
        appContext.settingsDao.set(SettingsDao.WHAT_TO_BUILD_TECH,
                levels.stream().map(Enum::name).collect(Collectors.joining(",")));
        appContext.settingsDao.set(SettingsDao.WHAT_TO_BUILD_CATEGORY, category == null ? "" : category);
        showRanking();
    }

    private void showRanking() {
        support.reload();
        status.setText(summaries.getOrDefault(everything, " "));
        readSoldPerDay();
    }

    private void readSoldPerDay() {
        List<Integer> wanted = BuildRankingService.filtered(computed.getOrDefault(everything, List.of()),
                        techLevels, category).stream()
                .filter(row -> row.profit() > 0)
                .sorted(Comparator.comparingDouble(Ranked::iskPerHour).reversed())
                .limit(SOLD_PER_DAY_READS)
                .map(Ranked::productId)
                .filter(id -> !soldPerDay.containsKey(id))
                .toList();
        if (wanted.isEmpty()) {
            return;
        }
        BackgroundLoader.load(soldGeneration, () -> appContext.buildRankingService.soldPerDay(wanted), read -> {
            soldPerDay.putAll(read);
            support.reload();
        }, "how many sell a day", failure -> {
        });
    }

    private void rank() {
        IndustryService.Settings settings = calculatorSettings.get();
        boolean scope = everything;
        ranking = true;
        rankButton.setEnabled(false);
        scopeCombo.setEnabled(false);
        progress.setValue(0);
        progress.setString("Starting...");
        progress.setVisible(true);
        status.setText(scope ? "Working out every blueprint in EVE with the Calculator's settings - this takes "
                + "about a minute..." : "Working out each of your blueprints with the Calculator's settings...");
        BackgroundLoader.load(generation,
                () -> appContext.buildRankingService.rank(settings, scope, (done, total) ->
                        SwingUtilities.invokeLater(() -> {
                            progress.setMaximum(total);
                            progress.setValue(done);
                            progress.setString(done + " of " + total);
                        })),
                rows -> {
                    computed.put(scope, rows);
                    summaries.put(scope, summary(rows.size(), scope, settings,
                            characterName(settings.characterId())));
                    fillCategories();
                    finish();
                    showRanking();
                }, "the blueprint ranking", failure -> {
                    finish();
                    status.setText("Couldn't rank the blueprints - see the log.");
                });
    }

    private void finish() {
        ranking = false;
        rankButton.setEnabled(true);
        scopeCombo.setEnabled(true);
        progress.setVisible(false);
    }

    private void fillCategories() {
        Set<String> names = new TreeSet<>();
        computed.values().forEach(rows -> names.addAll(BuildRankingService.categories(rows)));
        if (category != null) {
            names.add(category);
        }
        List<String> items = new ArrayList<>();
        items.add(ALL_CATEGORIES);
        items.addAll(names);
        filling = true;
        try {
            categoryCombo.removeAllItems();
            items.forEach(categoryCombo::addItem);
            categoryCombo.setSelectedItem(category == null ? ALL_CATEGORIES : category);
        } finally {
            filling = false;
        }
    }

    private String characterName(Long characterId) {
        return characterId == null ? null : appContext.characterService.listCharacters().stream()
                .filter(character -> character.characterId() == characterId)
                .map(EveCharacter::characterName).findFirst().orElse(null);
    }

    static String summary(int count, boolean everything, IndustryService.Settings settings, String characterName) {
        if (count == 0) {
            return everything ? "No blueprints could be worked out - see the log."
                    : "None of your blueprints or your corporations' can be built - run Update > Blueprints and "
                    + "Corporation, or rank All in EVE.";
        }
        String ranked = String.format(Locale.US, "%,d blueprint%s %s ranked at %s with the Calculator's settings: "
                        + "%s%s in %s, %s, %s.", count, count == 1 ? "" : "s",
                everything ? "in EVE" : "of yours and your corporations'",
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
                characterName == null ? "" : characterName + ", ", settings.structure(), settings.systemName(),
                settings.rigs().isEmpty() ? "no rigs" : settings.rigs().size() == 1 ? "1 rig"
                        : settings.rigs().size() + " rigs", settings.buildMode());
        return ranked + " Double-click one to open it in the Calculator.";
    }
}
