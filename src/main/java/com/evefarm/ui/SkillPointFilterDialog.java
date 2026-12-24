package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.SkillPointFilter;
import com.evefarm.service.ItemIconService;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SkillPointFilterDialog extends JDialog {

    private static final int SCROLL_BAR_ROOM = 24;

    private final AppContext appContext;
    private final Map<Long, JCheckBox> enabledBoxes = new LinkedHashMap<>();
    private final Map<Long, JSpinner> minimumSpinners = new LinkedHashMap<>();

    public SkillPointFilterDialog(Window owner, AppContext appContext) {
        super(owner, "Skill Point Filters", ModalityType.APPLICATION_MODAL);
        this.appContext = appContext;
        buildUi();
        pack();
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        Long mainCharacterId = appContext.characterService.mainCharacterId().orElse(null);
        JPanel rows = new JPanel(new GridBagLayout());
        JLabel extraHeader = UiColors.mutedLabel("Extra SP kept");
        extraHeader.setToolTipText("Skill points above 5,000,000 that you never want to extract");
        addRow(rows, 0, UiColors.mutedLabel("Character"), UiColors.mutedLabel("Tracked"), extraHeader);

        for (EveCharacter character : appContext.characterService.listCharactersMainFirst()) {
            long characterId = character.characterId();
            SkillPointFilter filter = appContext.skillPointFilterDao.find(characterId);
            JLabel name = new JLabel(character.characterName(), MainCharacterMarks.portrait(
                    appContext.itemIconService, mainCharacterId, characterId, ItemIconService.RENDER_SIZE),
                    SwingConstants.LEADING);
            name.setIconTextGap(8);
            name.putClientProperty("html.disable", Boolean.TRUE);
            JCheckBox enabledBox = new JCheckBox("", filter.enabled());
            JSpinner minimumSpinner = Inputs.whole(
                    new SpinnerNumberModel(filter.minimumSp(), 0L, 2_000_000_000L, 500_000L));
            enabledBoxes.put(characterId, enabledBox);
            minimumSpinners.put(characterId, minimumSpinner);
            addRow(rows, enabledBoxes.size(), name, enabledBox, minimumSpinner);
        }

        JPanel top = new JPanel(new BorderLayout());
        top.add(rows, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(top, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        Dimension size = rows.getPreferredSize();
        scroll.setPreferredSize(new Dimension(size.width + SCROLL_BAR_ROOM, Math.clamp(size.height, 120, 420)));

        Dialogs.fill(this, scroll, Dialogs.confirming(this, Dialogs.save(this::onSave), Dialogs.cancel(this)));
    }

    private static void addRow(JPanel rows, int row, JComponent... cells) {
        GridBagConstraints place = new GridBagConstraints();
        place.gridy = row;
        place.anchor = GridBagConstraints.WEST;
        for (JComponent cell : cells) {
            place.insets = new Insets(3, 0, 3, cell == cells[cells.length - 1] ? 0 : 28);
            rows.add(cell, place);
        }
    }

    private void onSave() {
        for (Map.Entry<Long, JCheckBox> entry : enabledBoxes.entrySet()) {
            long characterId = entry.getKey();
            boolean enabled = entry.getValue().isSelected();
            long minimumSp = ((Number) minimumSpinners.get(characterId).getValue()).longValue();
            appContext.skillPointFilterDao.upsert(characterId, enabled, minimumSp);
        }
        dispose();
    }
}
