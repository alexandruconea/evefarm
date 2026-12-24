package com.evefarm.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;

final class TileLine extends Tile {

    static final int PADDING = 4;
    static final int GAP = 8;

    private final JLabel picture = new JLabel();
    private final JLabel name = new JLabel();
    private final JLabel detail = UiColors.mutedLabel("");
    private final JPanel texts = new JPanel(new GridLayout(0, 1));

    TileLine(Icon icon, String title, String below) {
        super(new BorderLayout(GAP, 0));
        setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        for (JLabel label : List.of(name, detail)) {
            label.putClientProperty("html.disable", Boolean.TRUE);
        }
        texts.setOpaque(false);
        texts.add(name);
        add(picture, BorderLayout.WEST);
        add(texts, BorderLayout.CENTER);
        show(icon, title, below);
    }

    void show(Icon icon, String title, String below) {
        picture.setIcon(icon);
        name.setText(title);
        detail.setText(below);
        if (below == null || below.isEmpty()) {
            texts.remove(detail);
        } else if (detail.getParent() == null) {
            texts.add(detail);
        }
    }

    JLabel name() {
        return name;
    }
}
