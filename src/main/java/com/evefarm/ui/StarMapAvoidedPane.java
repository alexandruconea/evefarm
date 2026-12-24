package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.ui.StarMapList.Entry;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Collection;
import java.util.List;

final class StarMapAvoidedPane extends JPanel {

    interface Actions {

        List<StarMap.Place> suggest(String text);

        boolean avoid(String system);

        void stopAvoiding(int[] systems);

        void stopAvoidingAll();

        void choose(int[] systems);
    }

    private static final int WIDTH = 300;
    private static final int MOST_ROWS = 10;
    private static final int GAP = 8;

    private final JTextField field = new JTextField();
    private final StarMapList list;
    private final JScrollPane scroll;
    private final JLabel hint = UiColors.mutedLabel("<html>Routes may go through any system. Type one<br>above, or "
            + "right-click it on the map.</html>");
    private final JButton clearButton = new JButton("Avoid Nothing", Icons.CLEAR);

    StarMapAvoidedPane(Actions actions) {
        super(new BorderLayout(0, GAP));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        list = new StarMapList(actions::choose, actions::stopAvoiding);
        scroll = list.scrolling();
        SuggestionPopup.install(field, InlineCompletion.Use.KNOWN_NAME, actions::suggest, StarMap.Place::name,
                StarMap.Place::detail);
        Inputs.hint(field, "Add a system to avoid");
        field.addActionListener(e -> add(actions));
        clearButton.addActionListener(e -> actions.stopAvoidingAll());

        JLabel title = Titles.section("Systems your routes avoid");
        JPanel top = new JPanel(new BorderLayout(0, GAP));
        top.setOpaque(false);
        top.add(title, BorderLayout.NORTH);
        top.add(field, BorderLayout.CENTER);
        JPanel systems = new JPanel(new BorderLayout());
        systems.setOpaque(false);
        systems.add(hint, BorderLayout.NORTH);
        systems.add(scroll, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(systems, BorderLayout.CENTER);
        add(clearButton, BorderLayout.SOUTH);
    }

    private void add(Actions actions) {
        if (field.getText().isBlank()) {
            return;
        }
        if (actions.avoid(field.getText())) {
            field.setText("");
        } else {
            Inputs.reject(field, "There is no system with this name");
        }
    }

    void startTyping() {
        field.requestFocusInWindow();
    }

    void show(StarMap map, Collection<Integer> avoided, StarMapColors colors) {
        list.show(avoided.stream().map(i -> {
            StarSystem system = map.system(i);
            return new Entry(colors.security(system.security()), system.name(), system.region(),
                    system.securityText(), i);
        }).toList());
        hint.setVisible(avoided.isEmpty());
        scroll.setVisible(!avoided.isEmpty());
        clearButton.setVisible(!avoided.isEmpty());
        scroll.setPreferredSize(new Dimension(WIDTH,
                Math.min(avoided.size(), MOST_ROWS) * list.getFixedCellHeight()));
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(Math.max(size.width, WIDTH), size.height);
    }
}
