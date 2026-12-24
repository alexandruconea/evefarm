package com.evefarm.ui;

import com.evefarm.model.AssetRow;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.util.Text;

import javax.swing.CellRendererPane;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.table.TableCellRenderer;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

final class AssetsTable extends CardTable {

    private static final int PICTURE_GAP = 8;
    private static final int GAP = 12;
    private static final Icon NO_PICTURE = FontAwesome.icon("location-dot", FontAwesome::neutral, 16,
            ItemIconService.RENDER_SIZE, ItemIconService.RENDER_SIZE);

    private record Span(int left, int width) {
    }

    private record Sum(String text, int left, int right) {
    }

    private final AssetCards stations;
    private final ItemIconService icons;
    private final CellRendererPane stamp = new CellRendererPane();
    private final JLabel title = new JLabel();
    private final JLabel detail = UiColors.mutedLabel("");
    private final JLabel sum = new JLabel();

    AssetsTable(AssetCards stations, ItemIconService icons) {
        super(stations);
        this.stations = stations;
        this.icons = icons;
        setRowSorter(stations.headerSorter());
        title.setIconTextGap(PICTURE_GAP);
        title.putClientProperty("html.disable", Boolean.TRUE);
        add(stamp);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showMenu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showMenu(e);
            }
        });
    }

    private void showMenu(MouseEvent e) {
        int row = rowAtPoint(e.getPoint());
        if (e.isPopupTrigger() && isHead(row)) {
            JMenuItem copy = new JMenuItem("Copy Location");
            copy.addActionListener(a -> Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(place(row).name()), null));
            JPopupMenu menu = new JPopupMenu();
            menu.add(copy);
            menu.show(this, e.getX(), e.getY());
        }
    }

    private AssetRow.Place place(int row) {
        return stations.rowAt(row).station().place();
    }

    @Override
    int indent(boolean head, int column) {
        return !head && column == 0 ? INDENT : 0;
    }

    @Override
    public boolean isCellSelected(int row, int column) {
        return !isHead(row) && super.isCellSelected(row, column);
    }

    @Override
    public int[] getSelectedRows() {
        return IntStream.of(super.getSelectedRows()).filter(row -> !isHead(row)).toArray();
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component cell = super.prepareRenderer(renderer, row, column);
        if (isHead(row) && cell instanceof JLabel label) {
            label.setText("");
        }
        return cell;
    }

    @Override
    void paintHead(Graphics graphics, int row) {
        write(row);
        for (Sum shown : sums(row)) {
            sum.setText(shown.text());
            stamp(graphics, sum, shown.left(), row, shown.right() - shown.left());
        }
        Span room = roomForTitle(row);
        int width = Math.min(title.getPreferredSize().width, room.width());
        stamp(graphics, title, room.left(), row, width);
        int detailWidth = detail.getPreferredSize().width;
        if (width + GAP + detailWidth <= room.width()) {
            stamp(graphics, detail, room.left() + width + GAP, row, detailWidth);
        }
    }

    private void write(int row) {
        AssetCards.Station station = stations.rowAt(row).station();
        title.setText(station.place().name());
        title.setIcon(station.place().typeId() == null ? NO_PICTURE
                : icons.liveImage(EveImage.item(station.place().typeId()), ItemIconService.RENDER_SIZE));
        int items = station.assets().size();
        detail.setText(items == 1 ? "1 item" : Text.count(items) + " items");
    }

    private void stamp(Graphics graphics, JLabel label, int x, int row, int width) {
        stamp.paintComponent(graphics, label, this, x, row * ROW_HEIGHT, width, ROW_HEIGHT);
    }

    private List<Sum> sums(int row) {
        List<Sum> sums = new ArrayList<>();
        int end = 0;
        for (int column = 0; column < getColumnCount(); column++) {
            end += getColumnModel().getColumn(column).getWidth();
            if (AssetCards.hasSum(key(column))) {
                sum.setText(getValueAt(row, column).toString());
                int right = end - paddingAfter(column);
                sums.add(new Sum(sum.getText(), right - sum.getPreferredSize().width, right));
            }
        }
        return sums;
    }

    private Span roomForTitle(int row) {
        Span widest = new Span(CARD_PADDING, 0);
        int left = CARD_PADDING;
        for (Sum shown : sums(row)) {
            widest = wider(widest, new Span(left, shown.left() - GAP - left));
            left = shown.right() + GAP;
        }
        return wider(widest, new Span(left, getWidth() - paddingAfter(getColumnCount() - 1) - left));
    }

    private static Span wider(Span first, Span second) {
        return second.width() > first.width() ? second : first;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int row = rowAtPoint(event.getPoint());
        if (!isHead(row)) {
            return super.getToolTipText(event);
        }
        write(row);
        return title.getPreferredSize().width > roomForTitle(row).width() ? title.getText() : null;
    }
}
