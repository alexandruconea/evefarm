package com.evefarm.ui;

import com.evefarm.model.TrackerSnapshot;
import com.evefarm.model.ValueSummary;
import com.evefarm.model.ValueSummary.Item;
import com.evefarm.model.ValueSummary.Today;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.util.IskFormatter;
import com.evefarm.util.Text;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class ValueCard {

    record Owner(Icon picture, String name, String note) {
    }

    private static final Set<String> ALWAYS_LISTED = Set.of(TrackerSnapshot.WALLET, TrackerSnapshot.ASSETS,
            TrackerSnapshot.SELL_ORDERS);
    private static final String NOTHING = "—";
    private static final String WIDEST_LINE = "99,999,999.00 ISK + 99,999 LP   999,999,999.00 ISK";
    private static final int PADDING = 10;
    private static final int ROW_GAP = 5;
    private static final int COLUMN_GAP = 14;
    private static final int TILE_GAP = 8;

    private final ItemIconService icons;
    private final CardPanel card = new CardPanel(new GridBagLayout());

    ValueCard(ItemIconService icons) {
        this.icons = icons;
    }

    JComponent component() {
        return card;
    }

    static List<String> parts(ValueSummary... shown) {
        return TrackerSnapshot.VALUE_PARTS.keySet().stream()
                .filter(part -> ALWAYS_LISTED.contains(part) || Arrays.stream(shown)
                        .anyMatch(summary -> summary != null && summary.part(part) > 0))
                .toList();
    }

    void show(Owner owner, ValueSummary summary, Collection<String> parts) {
        card.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(PADDING, 0, 0, 0);
        card.add(header(owner), c);
        JLabel total = new JLabel(isk(summary == null ? 0 : summary.total()));
        Titles.figure(total);
        c.insets = new Insets(2, 0, 0, 0);
        card.add(total, c);
        c.insets = new Insets(PADDING, 0, 0, 0);
        card.add(breakdown(summary, parts), c);
        c.insets = new Insets(PADDING + ROW_GAP, 0, PADDING, 0);
        card.add(highlights(summary), c);
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridx = 0;
        filler.weighty = 1;
        card.add(Box.createVerticalGlue(), filler);
        card.revalidate();
        card.repaint();
    }

    private static JComponent header(Owner owner) {
        JPanel header = transparent(new BorderLayout(TileLine.GAP, 0));
        JLabel name = new ClippedLabel();
        name.setText(owner.name());
        Titles.headline(name);
        header.add(new JLabel(owner.picture()), BorderLayout.WEST);
        header.add(name, BorderLayout.CENTER);
        if (owner.note() != null) {
            header.add(UiColors.mutedLabel(owner.note()), BorderLayout.EAST);
        }
        return header;
    }

    private static JComponent breakdown(ValueSummary summary, Collection<String> parts) {
        JPanel rows = transparent(new GridBagLayout());
        double total = summary == null ? 0 : summary.total();
        int row = 0;
        for (String part : parts) {
            double value = summary == null ? 0 : summary.part(part);
            double share = total > 0 ? value / total : 0;
            addCell(rows, new JLabel(part), row, 0, part);
            addCell(rows, new ShareBar(share), row, 1, part);
            addCell(rows, UiColors.mutedLabel(ShareBar.text(share)), row, 2, part);
            addCell(rows, amount(value), row++, 3, part);
        }
        return rows;
    }

    private static void addCell(JPanel rows, JComponent cell, int row, int column, String part) {
        cell.setToolTipText(TrackerCombinationsDialog.PART_TIPS.get(part));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.insets = new Insets(ROW_GAP, column == 0 ? 0 : COLUMN_GAP, ROW_GAP, 0);
        c.anchor = column == 0 ? GridBagConstraints.WEST : GridBagConstraints.EAST;
        if (cell instanceof ShareBar) {
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
        }
        rows.add(cell, c);
    }

    private JComponent highlights(ValueSummary summary) {
        JPanel tiles = new JPanel(new ResponsiveGrid(TILE_GAP)) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(getMinimumSize().width, super.getPreferredSize().height);
            }
        };
        tiles.setOpaque(false);
        Today today = summary == null ? null : summary.today();
        JComponent earned = tile(FontAwesome.icon("wallet", FontAwesome::neutral, ItemIconService.RENDER_SIZE),
                "Earned Today", earned(today), today == null ? 0 : today.total());
        earned.setToolTipText(todayTip(today));
        tiles.add(earned);
        tiles.add(best("Best Asset", summary == null ? null : summary.bestAsset()));
        tiles.add(best("Best Ship", summary == null ? null : summary.bestShip()));
        tiles.add(best("Best Module", summary == null ? null : summary.bestModule()));
        return tiles;
    }

    private JComponent best(String kind, Item item) {
        boolean known = item != null && item.value() > 0;
        return tile(icons.liveImage(known ? EveImage.item(item.typeId()) : null, ItemIconService.RENDER_SIZE),
                known ? item.name() : NOTHING, kind, known ? item.value() : 0);
    }

    private JComponent tile(Icon picture, String title, String note, double value) {
        Tile tile = new Tile(new BorderLayout(TileLine.GAP, 0));
        tile.setBackground(card.getBackground());
        tile.fill(Tile.opened(tile));
        tile.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JPanel texts = transparent(new GridLayout(2, 1));
        JLabel name = new ClippedLabel();
        name.setText(title);
        name.setPreferredSize(new Dimension(name.getFontMetrics(name.getFont()).stringWidth(WIDEST_LINE),
                name.getPreferredSize().height));
        texts.add(name);
        JPanel below = transparent(new BorderLayout(COLUMN_GAP, 0));
        JLabel detail = new ClippedLabel();
        detail.setText(note);
        detail.setForeground(UiColors.muted());
        below.add(detail, BorderLayout.CENTER);
        below.add(amount(value), BorderLayout.EAST);
        texts.add(below);
        tile.add(new JLabel(picture), BorderLayout.WEST);
        tile.add(texts, BorderLayout.CENTER);
        return tile;
    }

    private static JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static JLabel amount(double value) {
        JLabel label = new JLabel(isk(value), SwingConstants.RIGHT);
        if (value <= 0) {
            label.setForeground(UiColors.muted());
        }
        return label;
    }

    private static String isk(double value) {
        return value > 0 ? IskFormatter.format(value) : NOTHING;
    }

    static String earned(Today today) {
        if (today == null || today.lp() == 0) {
            return "From missions";
        }
        String points = Text.count(today.lp()) + " LP";
        return today.isk() == 0 ? points : IskFormatter.format(today.isk()) + " + " + points;
    }

    private static String todayTip(Today today) {
        String tip = "ISK from missions and the LP earned today, as in LP Store > Report";
        if (today != null && today.targetIskPerLp() > 0) {
            tip += ". The total counts the LP at " + String.format(Locale.US, "%,.0f ISK/LP", today.targetIskPerLp())
                    + ", your target set with Set ISK/LP Target... in Offers";
        }
        return tip;
    }
}
