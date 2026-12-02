package com.evefarm.ui;

import com.evefarm.model.StructureRig;
import com.evefarm.service.IndustryCalculator.Facility;
import com.evefarm.service.IndustryCalculator.Security;
import com.evefarm.service.IndustryCalculator.Structure;
import com.evefarm.service.StructureRigs;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class StructureRigsDialog extends JDialog {

    record Choice(Structure structure, List<StructureRig> rigs) {
    }

    private static final String NO_RIG = "No rig";
    private static final int SLOTS = 3;
    private static final int SLOT_WIDTH = 360;

    private final Map<Structure, List<StructureRig>> fitted;
    private final Security security;
    private final List<JComboBox<Object>> slots = new ArrayList<>();
    private final List<JLabel> effects = new ArrayList<>();
    private Structure structure;
    private boolean filling;
    private Choice choice;

    private StructureRigsDialog(Component parent, String title, List<Structure> structures, Structure current,
                                Map<Structure, List<StructureRig>> fitted, Security security, String note) {
        super(SwingUtilities.getWindowAncestor(parent), title, ModalityType.APPLICATION_MODAL);
        this.fitted = new EnumMap<>(Structure.class);
        this.fitted.putAll(fitted);
        this.security = security;
        this.structure = current;

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        int row = 0;
        if (structures.size() > 1) {
            JComboBox<Structure> structureCombo = new JComboBox<>(structures.toArray(new Structure[0]));
            structureCombo.setSelectedItem(current);
            ComboSizing.options(structureCombo);
            structureCombo.addActionListener(e -> {
                this.fitted.put(structure, chosen());
                structure = (Structure) structureCombo.getSelectedItem();
                fill();
                fitHeight();
            });
            place(form, UiColors.mutedLabel("Structure"), 0, row);
            place(form, structureCombo, 1, row++);
        }
        for (int i = 0; i < SLOTS; i++) {
            JComboBox<Object> slot = new JComboBox<>();
            slot.setMaximumRowCount(20);
            ComboSizing.fix(slot, SLOT_WIDTH);
            int index = i;
            slot.addActionListener(e -> slotChanged(index));
            JLabel effect = UiColors.mutedLabel("");
            slots.add(slot);
            effects.add(effect);
            place(form, UiColors.mutedLabel("Rig " + (i + 1)), 0, row);
            place(form, slot, 1, row++);
            place(form, effect, 1, row++);
        }
        JLabel help = UiColors.mutedLabel("");
        wrap(help, note);
        GridBagConstraints c = constraints(1, row);
        c.insets = new Insets(10, 0, 4, 10);
        form.add(help, c);

        JButton save = new JButton("Save", Icons.SAVE);
        save.addActionListener(e -> {
            choice = new Choice(structure, chosen());
            dispose();
        });
        JButton cancel = new JButton("Cancel", Icons.CANCEL);
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ButtonSizing.row(6, save, cancel));

        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(save);
        fill();
        pack();
        setLocationRelativeTo(parent);
    }

    static Optional<Choice> choose(Component parent, String title, List<Structure> structures, Structure current,
                                   Map<Structure, List<StructureRig>> fitted, Security security, String note) {
        StructureRigsDialog dialog = new StructureRigsDialog(parent, title, structures, current, fitted, security,
                note);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.choice);
    }

    static String summary(int fitted, List<StructureRig> forProduct) {
        if (fitted == 0) {
            return "None fitted";
        }
        if (forProduct == null) {
            return fitted + " fitted";
        }
        return fitted + " fitted, " + (forProduct.isEmpty() ? "none" : String.valueOf(forProduct.size())) + " used";
    }

    static String effect(StructureRig rig, Security security) {
        double strength = Facility.strength(rig, security);
        String where = switch (security) {
            case HIGH -> "high-sec";
            case LOW -> "low-sec";
            case NULL -> "null-sec";
        };
        if (strength <= 0) {
            return "No bonus in " + where + ". Covers " + rig.covers();
        }
        List<String> parts = new ArrayList<>();
        if (rig.material() > 0) {
            parts.add("-" + percent(rig.material() * strength) + "% materials");
        }
        if (rig.time() > 0) {
            parts.add("-" + percent(rig.time() * strength) + "% time");
        }
        return String.join(" and ", parts) + " in " + where + " for " + rig.covers();
    }

    private static String percent(double fraction) {
        return BigDecimal.valueOf(fraction * 100).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
                .toPlainString();
    }

    private void fill() {
        filling = true;
        try {
            List<StructureRig> available = StructureRigs.fitting(structure);
            List<StructureRig> current = fitted.getOrDefault(structure, List.of());
            for (int i = 0; i < SLOTS; i++) {
                JComboBox<Object> slot = slots.get(i);
                slot.removeAllItems();
                slot.addItem(NO_RIG);
                available.forEach(slot::addItem);
                slot.setSelectedItem(i < current.size() ? current.get(i) : NO_RIG);
            }
        } finally {
            filling = false;
        }
        for (int i = 0; i < SLOTS; i++) {
            describe(i);
        }
    }

    private void slotChanged(int index) {
        if (filling) {
            return;
        }
        if (slots.get(index).getSelectedItem() instanceof StructureRig rig) {
            filling = true;
            try {
                for (int i = 0; i < SLOTS; i++) {
                    if (i != index && slots.get(i).getSelectedItem() instanceof StructureRig other
                            && other.family() == rig.family()) {
                        slots.get(i).setSelectedItem(NO_RIG);
                        describe(i);
                    }
                }
            } finally {
                filling = false;
            }
        }
        describe(index);
        fitHeight();
    }

    private void describe(int index) {
        Object selected = slots.get(index).getSelectedItem();
        wrap(effects.get(index), selected instanceof StructureRig rig ? effect(rig, security) : "");
    }

    private void fitHeight() {
        if (isDisplayable()) {
            Dimension preferred = getPreferredSize();
            setSize(Math.max(getWidth(), preferred.width), preferred.height);
            validate();
        }
    }

    private List<StructureRig> chosen() {
        List<StructureRig> rigs = new ArrayList<>();
        for (JComboBox<Object> slot : slots) {
            if (slot.getSelectedItem() instanceof StructureRig rig) {
                rigs.add(rig);
            }
        }
        return List.copyOf(rigs);
    }

    static void wrap(JLabel label, String text) {
        if (text.isEmpty()) {
            label.setText("");
            label.setPreferredSize(new Dimension(SLOT_WIDTH, 0));
            return;
        }
        label.setText("<html>" + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                + "</html>");
        View view = (View) label.getClientProperty(BasicHTML.propertyKey);
        view.setSize(SLOT_WIDTH, 0);
        label.setPreferredSize(new Dimension(SLOT_WIDTH, (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS))));
    }

    private static void place(JPanel form, JComponent component, int column, int row) {
        form.add(component, constraints(column, row));
    }

    private static GridBagConstraints constraints(int column, int row) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(3, 0, 3, 10);
        return c;
    }
}
