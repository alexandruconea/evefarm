package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.ValueSummary;
import com.evefarm.service.CharacterService;
import com.evefarm.service.CorporationService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.service.ValueSummaryService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import java.awt.BorderLayout;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class ValuesPanel extends TabPanel {

    private record Loaded(List<CorporationService.Card> cards, ValueSummary grandTotal) {
    }

    private final CharacterService characterService;
    private final CorporationService corporationService;
    private final ValueSummaryService valueSummaryService;
    private final SettingsDao settingsDao;
    private final AtomicInteger totalGeneration = new AtomicInteger();
    private final AtomicInteger characterGeneration = new AtomicInteger();
    private final ItemIconService icons;
    private final ValueCard grandTotalCard;
    private final ValueCard characterCard;
    private final ValueCard corporationCard;
    private final JComboBox<String> corporationCombo = new JComboBox<>();
    private final JCheckBox corporationsInTotalBox = new JCheckBox("Add the corporations to the Grand Total");
    private final JPanel corporationControls = new JPanel();
    private List<CorporationService.Card> cards = List.of();
    private ValueSummary grandTotal;
    private EveCharacter character;
    private ValueSummary characterValues;
    private boolean fillingCorporations;

    public ValuesPanel(AppContext appContext) {
        this(appContext.characterService, appContext.corporationService, appContext.valueSummaryService,
                appContext.settingsDao, appContext.itemIconService);
    }

    ValuesPanel(CharacterService characterService, CorporationService corporationService,
                ValueSummaryService valueSummaryService, SettingsDao settingsDao, ItemIconService icons) {
        this.characterService = characterService;
        this.corporationService = corporationService;
        this.valueSummaryService = valueSummaryService;
        this.settingsDao = settingsDao;
        this.icons = icons;
        grandTotalCard = new ValueCard(icons);
        characterCard = new ValueCard(icons);
        corporationCard = new ValueCard(icons);
        initComponents();
        postInit();
    }

    private void postInit() {
        setLayout(new BorderLayout());
        cardsContainer.setOpaque(false);
        cardsContainer.setLayout(new ResponsiveGrid(20));
        cardsScrollPane.setBorder(BorderFactory.createEmptyBorder());
        FillViewportPanel content = new FillViewportPanel();
        content.setBorder(BorderFactory.createEmptyBorder(2, 12, 12, 12));
        content.add(cardsContainer, BorderLayout.NORTH);
        cardsScrollPane.setViewportView(content);

        ComboSizing.names(corporationCombo);
        ComboFilter.install(corporationCombo);
        corporationCombo.setToolTipText("The corporation shown in the third card");
        corporationCombo.addActionListener(e -> {
            if (!fillingCorporations) {
                showCards();
            }
        });
        corporationsInTotalBox.setToolTipText("Count the wallets, assets and sell orders of your corporations in "
                + "the Grand Total too. They belong to the corporation, not to you, so they are left out at first");
        corporationsInTotalBox.setSelected("true".equals(settingsDao.getOrDefault(
                SettingsDao.CORPORATIONS_IN_GRAND_TOTAL, "false")));
        corporationsInTotalBox.addActionListener(e -> {
            settingsDao.set(SettingsDao.CORPORATIONS_IN_GRAND_TOTAL,
                    String.valueOf(corporationsInTotalBox.isSelected()));
            showCards();
        });
        corporationControls.setOpaque(false);
        corporationControls.setLayout(new BoxLayout(corporationControls, BoxLayout.X_AXIS));
        corporationControls.add(new JLabel("Corporation:"));
        corporationControls.add(Box.createHorizontalStrut(6));
        corporationControls.add(corporationCombo);
        corporationControls.add(Box.createHorizontalStrut(16));
        corporationControls.add(corporationsInTotalBox);
        JPanel controls = new JPanel(new WrapFlowLayout(6, 6));
        controls.setBorder(BorderFactory.createEmptyBorder(4, 6, 0, 10));
        controls.add(characterLabel);
        controls.add(characterCombo);
        controls.add(Box.createHorizontalStrut(20));
        controls.add(corporationControls);
        add(controls, BorderLayout.NORTH);
        add(cardsScrollPane, BorderLayout.CENTER);

        characterCombo.addActionListener(e -> loadCharacter());

        cardsContainer.add(grandTotalCard.component());
        cardsContainer.add(characterCard.component());
        cardsContainer.add(corporationCard.component());
        corporationControls.setVisible(false);
        showCards();
        reloadCharacters(true);
    }

    @Override
    public void onShown() {
        reloadCharacters(false);
    }

    @Override
    public void refreshCharacterFilter() {
        reloadCharacters(true);
    }

    private void reloadCharacters(boolean selectMain) {
        characterCombo.reload(selectMain);

        BackgroundLoader.load(totalGeneration, () -> new Loaded(corporationService.cards(),
                valueSummaryService.summarizeGrandTotal()), this::show, "the values");
        loadCharacter();
    }

    private void loadCharacter() {
        EveCharacter selected = characterCombo.selectedCharacter();
        if (selected == null) {
            characterGeneration.incrementAndGet();
            show(null, null);
            return;
        }
        BackgroundLoader.load(characterGeneration,
                () -> valueSummaryService.summarizeCharacter(selected.characterId()),
                values -> show(selected, values), "the character's values");
    }

    private void show(EveCharacter newCharacter, ValueSummary values) {
        character = newCharacter;
        characterValues = values;
        showCards();
    }

    private void show(Loaded loaded) {
        cards = loaded.cards();
        grandTotal = loaded.grandTotal();
        Object previous = corporationCombo.getSelectedItem();
        fillingCorporations = true;
        try {
            corporationCombo.removeAllItems();
            cards.forEach(card -> corporationCombo.addItem(card.corporation().label()));
            if (previous != null) {
                corporationCombo.setSelectedItem(previous);
            }
        } finally {
            fillingCorporations = false;
        }
        corporationControls.setVisible(!cards.isEmpty());
        showCards();
    }

    private void showCards() {
        Object chosen = corporationCombo.getSelectedItem();
        CorporationService.Card corporation = cards.stream()
                .filter(card -> card.corporation().label().equals(chosen)).findFirst().orElse(null);
        boolean together = corporationsInTotalBox.isSelected() && corporation != null;
        ValueSummary total = together && grandTotal != null ? withCorporations(grandTotal, cards) : grandTotal;
        ValueSummary corporationValues = corporation == null ? null : corporation.summary();
        List<String> parts = ValueCard.parts(total, characterValues, corporationValues);
        grandTotalCard.show(new ValueCard.Owner(FontAwesome.icon("users", FontAwesome::neutral,
                ItemIconService.RENDER_SIZE), "Grand Total",
                together ? "Your characters and corporations" : "All your characters"), total, parts);
        characterCard.show(new ValueCard.Owner(picture(character == null ? null
                : EveImage.portrait(character.characterId())),
                character == null ? "Character" : character.characterName(), null), characterValues, parts);
        corporationCard.component().setVisible(corporation != null);
        if (corporation != null) {
            corporationCard.show(new ValueCard.Owner(picture(EveImage.logo(
                    corporation.corporation().corporationId())), corporation.corporation().label(), null),
                    corporationValues, parts);
        }
    }

    private Icon picture(EveImage image) {
        return icons.liveImage(image, ItemIconService.RENDER_SIZE);
    }

    static ValueSummary withCorporations(ValueSummary personal, List<CorporationService.Card> cards) {
        ValueSummary total = personal;
        for (CorporationService.Card card : cards) {
            total = total.with(card.summary());
        }
        return total;
    }

    private static final class FillViewportPanel extends ScrolledPanel {

        FillViewportPanel() {
            super(new BorderLayout(0, 20));
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() instanceof JViewport viewport && viewport.getWidth() >= getMinimumSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && viewport.getHeight() > getPreferredSize().height;
        }
    }

    private JLabel characterLabel;
    private CharacterCombo characterCombo;
    private JPanel cardsContainer;
    private JScrollPane cardsScrollPane;

    private void initComponents() {

        characterLabel = new JLabel();
        characterCombo = new CharacterCombo(characterService);
        cardsScrollPane = new JScrollPane();
        cardsContainer = new JPanel();

        characterLabel.setText("Character:");
    }
}
