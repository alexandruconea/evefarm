package com.evefarm.ui;

import com.evefarm.model.SkillInfo;
import com.evefarm.model.SkillRequirement;
import com.evefarm.service.SkillPlanText;
import com.evefarm.service.SkillPlanner;
import com.evefarm.util.Completions;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.List;
import java.util.Map;

final class SkillBrowserDialog extends JDialog {

    interface PlanAccess {
        int plannedLevel(int skillId);

        void add(int skillId, int level);
    }

    private final Map<Integer, SkillInfo> catalog;
    private final Map<Integer, Integer> trained;
    private final PlanAccess plan;
    private final JTextField searchField = new JTextField();
    private final SkillList list;
    private final JLabel nameLabel = new JLabel(" ");
    private final JLabel infoLabel = new JLabel(" ");
    private final JLabel statusLabel = new JLabel(" ");
    private final JTextArea requirementsArea = new JTextArea();
    private final JTextArea descriptionArea = new JTextArea();
    private final JButton[] levelButtons = new JButton[SkillPlanner.MAX_LEVEL];
    private SkillInfo selected;

    SkillBrowserDialog(Window owner, String planName, Map<Integer, SkillInfo> catalog, Map<Integer, Integer> trained,
                       PlanAccess plan) {
        super(owner, "Add Skills - " + planName, ModalityType.APPLICATION_MODAL);
        this.catalog = catalog;
        this.trained = trained;
        this.plan = plan;
        list = new SkillList(catalog.values(), skill -> trained.getOrDefault(skill.skillId(), 0),
                skill -> plan.plannedLevel(skill.skillId()), this::showSkill);
        buildUi();
        showSkill(null);
        setSize(new Dimension(920, 620));
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        Inputs.search(searchField, "Search skills");
        List<String> skills = Completions.shortestFirst(catalog.values().stream().map(SkillInfo::name));
        InlineCompletion.install(searchField, InlineCompletion.Use.SEARCH,
                typed -> Completions.ofSearch(typed, skills));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                list.search(searchField.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                list.search(searchField.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                list.search(searchField.getText());
            }
        });
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel left = new JPanel(new BorderLayout(0, 6));
        left.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        left.add(searchField, BorderLayout.NORTH);
        left.add(listScroll, BorderLayout.CENTER);

        Titles.headline(nameLabel);
        infoLabel.setForeground(UiColors.muted());
        JPanel header = new JPanel(new GridLayout(0, 1, 0, 4));
        header.add(nameLabel);
        header.add(infoLabel);
        header.add(statusLabel);

        for (int level = 1; level <= SkillPlanner.MAX_LEVEL; level++) {
            int target = level;
            JButton button = new JButton("Plan to " + SkillPlanText.roman(level), Icons.ADD);
            button.addActionListener(e -> addToPlan(target));
            levelButtons[level - 1] = button;
        }

        for (JTextArea area : List.of(requirementsArea, descriptionArea)) {
            area.setEditable(false);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setOpaque(false);
            area.setBorder(BorderFactory.createEmptyBorder());
        }
        JPanel texts = new JPanel(new BorderLayout(0, 14));
        texts.add(titled("Requires", requirementsArea), BorderLayout.NORTH);
        texts.add(titled("Description", descriptionArea), BorderLayout.CENTER);

        JScrollPane textsScroll = new JScrollPane(texts);
        textsScroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel right = new JPanel(new BorderLayout(0, 14));
        right.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        right.add(header, BorderLayout.NORTH);
        right.add(textsScroll, BorderLayout.CENTER);
        right.add(ButtonSizing.row(6, levelButtons), BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setDividerLocation(320);
        split.setBorder(BorderFactory.createEmptyBorder());

        Dialogs.fill(this, split, Dialogs.closing(this, Dialogs.close(this)));
    }

    private static JPanel titled(String title, JTextArea area) {
        JLabel label = Titles.section(title);
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.add(label, BorderLayout.NORTH);
        panel.add(area, BorderLayout.CENTER);
        return panel;
    }

    private void showSkill(SkillInfo skill) {
        selected = skill;
        if (skill == null) {
            nameLabel.setText("Choose a skill");
            infoLabel.setText(" ");
            statusLabel.setText(" ");
            requirementsArea.setText("");
            descriptionArea.setText("");
            for (JButton button : levelButtons) {
                button.setEnabled(false);
            }
            return;
        }
        int have = trained.getOrDefault(skill.skillId(), 0);
        int planned = plan.plannedLevel(skill.skillId());
        nameLabel.setText(skill.name());
        infoLabel.setText(skill.groupName() + "  ·  Rank " + skill.rank() + "  ·  " + skill.primaryAttribute()
                + " / " + skill.secondaryAttribute());
        String status = have > 0 ? "Trained to level " + SkillPlanText.roman(have) : "Not trained";
        if (planned > have) {
            status += "  ·  planned to " + SkillPlanText.roman(planned);
        }
        statusLabel.setText(status);
        requirementsArea.setText(requirementsText(skill));
        descriptionArea.setText(skill.description());
        descriptionArea.setCaretPosition(0);
        for (int level = 1; level <= SkillPlanner.MAX_LEVEL; level++) {
            levelButtons[level - 1].setEnabled(level > Math.max(have, planned));
        }
    }

    private String requirementsText(SkillInfo skill) {
        if (skill.requirements().isEmpty()) {
            return "Nothing - you can train it straight away.";
        }
        StringBuilder text = new StringBuilder();
        for (SkillRequirement requirement : skill.requirements()) {
            SkillInfo required = catalog.get(requirement.skillId());
            String name = required == null ? "Skill #" + requirement.skillId() : required.name();
            int have = trained.getOrDefault(requirement.skillId(), 0);
            int planned = plan.plannedLevel(requirement.skillId());
            String state = have >= requirement.level() ? "trained"
                    : planned >= requirement.level() ? "planned" : "missing";
            text.append(name).append(' ').append(SkillPlanText.roman(requirement.level()))
                    .append("  ·  ").append(state).append('\n');
        }
        return text.toString().strip();
    }

    private void addToPlan(int level) {
        if (selected == null) {
            return;
        }
        plan.add(selected.skillId(), level);
        showSkill(selected);
        list.repaint();
    }
}
