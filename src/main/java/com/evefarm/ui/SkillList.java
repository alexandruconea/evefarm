package com.evefarm.ui;

import com.evefarm.model.SkillInfo;
import com.evefarm.service.SkillPlanText;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

final class SkillList extends JList<SkillList.Line> {

    record Line(String group, List<SkillInfo> skills, SkillInfo skill) {

        boolean isGroup() {
            return skill == null;
        }

        @Override
        public String toString() {
            return isGroup() ? group : skill.name();
        }
    }

    private static final int GROUP_PADDING = 7;
    private static final int SKILL_PADDING = 4;
    private static final int SIDE_PADDING = 10;
    private static final int INDENT = 16;
    private static final int EDGE = 4;

    private final Collection<SkillInfo> catalog;
    private final ToIntFunction<SkillInfo> trained;
    private final ToIntFunction<SkillInfo> planned;
    private final Consumer<SkillInfo> onChosen;
    private final Set<String> opened = new HashSet<>();
    private final Set<String> closedInSearch = new HashSet<>();
    private String search = "";
    private SkillInfo chosen;
    private boolean rebuilding;

    SkillList(Collection<SkillInfo> catalog, ToIntFunction<SkillInfo> trained, ToIntFunction<SkillInfo> planned,
              Consumer<SkillInfo> onChosen) {
        this.catalog = catalog;
        this.trained = trained;
        this.planned = planned;
        this.onChosen = onChosen;
        setCellRenderer(new Row());
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setBackground(new JPanel().getBackground());
        addListSelectionListener(e -> {
            if (!rebuilding && !e.getValueIsAdjusting()) {
                choose();
            }
        });
        Clicks.onCards(this, this::groupAt, group -> setOpen(group, !isOpen(group)));
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(PointedRow.at(SkillList.this, e.getPoint()) < 0 ? null
                        : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        });
        PointedRow.install(this);
        onKey(KeyEvent.VK_SPACE, line -> openGroup(line, !isOpen(line.group())));
        onKey(KeyEvent.VK_ENTER, line -> openGroup(line, !isOpen(line.group())));
        onKey(KeyEvent.VK_RIGHT, line -> openGroup(line, true));
        onKey(KeyEvent.VK_LEFT, line -> openGroup(line, false));
        rebuild();
    }

    private String groupAt(Point point) {
        Line line = PointedRow.thingAt(this, point);
        return line != null && line.isGroup() ? line.group() : null;
    }

    private void onKey(int key, Consumer<Line> action) {
        String name = "SkillList." + key;
        Action run = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (getSelectedValue() != null) {
                    action.accept(getSelectedValue());
                }
            }
        };
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), name);
        getActionMap().put(name, run);
    }

    private void openGroup(Line line, boolean open) {
        if (line.isGroup()) {
            setOpen(line.group(), open);
        } else if (!open) {
            setSelectedIndex(rowOf(line.group()));
            ensureIndexIsVisible(getSelectedIndex());
        }
    }

    private void choose() {
        Line line = getSelectedValue();
        SkillInfo now = line == null ? null : line.skill();
        if (!Objects.equals(now, chosen)) {
            chosen = now;
            onChosen.accept(now);
        }
    }

    void search(String text) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        if (wanted.equals(search)) {
            return;
        }
        search = wanted;
        closedInSearch.clear();
        if (chosen != null) {
            opened.add(group(chosen));
        }
        rebuild();
    }

    boolean isOpen(String group) {
        return search.isEmpty() ? opened.contains(group) : !closedInSearch.contains(group);
    }

    private void setOpen(String group, boolean open) {
        Set<String> marked = search.isEmpty() ? opened : closedInSearch;
        if (open == search.isEmpty()) {
            marked.add(group);
        } else {
            marked.remove(group);
        }
        rebuild();
        Rectangle card = card(rowOf(group));
        int shown = getParent() instanceof JViewport viewport ? viewport.getHeight() : card.height;
        scrollRectToVisible(new Rectangle(0, card.y, 1, Math.min(card.height, shown)));
    }

    private int rowOf(Line line, List<Line> lines) {
        for (int row = 0; row < lines.size(); row++) {
            if (Objects.equals(lines.get(row).skill(), line.skill()) && lines.get(row).group().equals(line.group())) {
                return row;
            }
        }
        return rowOf(line.group());
    }

    private int rowOf(String group) {
        for (int row = 0; row < getModel().getSize(); row++) {
            if (getModel().getElementAt(row).group().equals(group)) {
                return row;
            }
        }
        return -1;
    }

    private static String group(SkillInfo skill) {
        return skill.groupName() == null ? "Other" : skill.groupName();
    }

    private void rebuild() {
        Map<String, List<SkillInfo>> groups = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        catalog.stream()
                .filter(skill -> skill.name().toLowerCase(Locale.ROOT).contains(search))
                .sorted(Comparator.comparing(SkillInfo::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(skill -> groups.computeIfAbsent(group(skill), name -> new ArrayList<>()).add(skill));
        List<Line> lines = new ArrayList<>();
        groups.forEach((group, skills) -> {
            lines.add(new Line(group, skills, null));
            if (isOpen(group)) {
                skills.forEach(skill -> lines.add(new Line(group, skills, skill)));
            }
        });
        Line selected = getSelectedValue();
        rebuilding = true;
        setListData(lines.toArray(Line[]::new));
        if (selected != null) {
            setSelectedIndex(rowOf(selected, lines));
        }
        rebuilding = false;
        choose();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    private Rectangle card(int row) {
        Line line = getModel().getElementAt(row);
        return getCellBounds(row, isOpen(line.group()) ? row + line.skills().size() : row);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Rectangle clip = graphics.getClipBounds();
        graphics.setColor(getBackground());
        graphics.fillRect(clip.x, clip.y, clip.width, clip.height);
        int pointed = PointedRow.of(this);
        for (int row = 0; row < getModel().getSize(); row++) {
            Line line = getModel().getElementAt(row);
            boolean current = row == pointed || row == getSelectedIndex() && isFocusOwner();
            if (line.isGroup() && isOpen(line.group())) {
                paintCard(graphics, card(row), Tile.opened(this));
            } else if (line.isGroup() && current) {
                paintCard(graphics, card(row), Tile.pointed(this));
            } else if (!line.isGroup() && row == getSelectedIndex()) {
                paintCard(graphics, inside(getCellBounds(row, row)), Tile.chosen(this));
            } else if (!line.isGroup() && current) {
                paintCard(graphics, inside(getCellBounds(row, row)), Tile.pointedInOpened(this));
            }
        }
        Graphics cells = graphics.create();
        getUI().paint(cells, this);
        cells.dispose();
    }

    private static Rectangle inside(Rectangle skill) {
        return new Rectangle(skill.x + EDGE, skill.y, skill.width - 2 * EDGE, skill.height);
    }

    private static void paintCard(Graphics graphics, Rectangle place, Color color) {
        Tile.paint(graphics, color, place.x, place.y + 1, place.width, place.height - 2);
    }

    private final class Row extends JPanel implements ListCellRenderer<Line> {

        private final JLabel name = new JLabel();
        private final JLabel detail = new JLabel();
        private final JLabel level = new JLabel();
        private final Font plain = name.getFont();
        private final Font bold = plain.deriveFont(Font.BOLD);

        private Row() {
            super(new BorderLayout(8, 0));
            setOpaque(false);
            for (JLabel label : List.of(name, detail, level)) {
                label.putClientProperty("html.disable", Boolean.TRUE);
            }
            JPanel right = new JPanel(new BorderLayout(6, 0));
            right.setOpaque(false);
            right.add(detail, BorderLayout.WEST);
            right.add(level, BorderLayout.EAST);
            add(name, BorderLayout.CENTER);
            add(right, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Line> list, Line line, int index,
                                                      boolean selected, boolean focused) {
            int padding = line.isGroup() ? GROUP_PADDING : SKILL_PADDING;
            setBorder(BorderFactory.createEmptyBorder(padding, SIDE_PADDING + (line.isGroup() ? 0 : INDENT), padding,
                    SIDE_PADDING));
            name.setText(line.toString());
            if (line.isGroup()) {
                long known = line.skills().stream().filter(skill -> trained.applyAsInt(skill) > 0).count();
                detail.setText(known + " of " + line.skills().size());
                detail.setFont(plain);
                detail.setForeground(UiColors.muted());
                level.setText("");
                level.setIcon(isOpen(line.group()) ? Icons.DROPDOWN : Icons.EXPAND);
                level.setVisible(true);
            } else {
                int have = trained.applyAsInt(line.skill());
                int goal = planned.applyAsInt(line.skill());
                detail.setText(have > 0 ? SkillPlanText.roman(have) : "");
                detail.setFont(bold);
                detail.setForeground(list.getForeground());
                level.setText(goal > have ? "→ " + SkillPlanText.roman(goal) : "");
                level.setForeground(Icons.accent());
                level.setIcon(null);
                level.setVisible(goal > have);
            }
            return this;
        }
    }
}
