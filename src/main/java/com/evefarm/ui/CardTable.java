package com.evefarm.ui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;

abstract class CardTable extends JTable {

    static final int ROW_HEIGHT = 30;
    static final int CARD_PADDING = 10;
    static final int INDENT = 22;

    private static final int CELL_PADDING = 4;
    private static final int CHEVRON_SPACE = 30;
    private static final int EDGE = 4;
    private static final String TOGGLE = "openOrCloseCard";

    private final CardTableModel<?> cards;

    CardTable(CardTableModel<?> cards) {
        super(cards);
        this.cards = cards;
        Clicks.onCards(this, point -> isHead(rowAtPoint(point)) ? rowAtPoint(point) : null, this::toggle);
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(isHead(rowAtPoint(e.getPoint())) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
            }
        });
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), TOGGLE);
        getActionMap().put(TOGGLE, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int row = getSelectionModel().getLeadSelectionIndex();
                if (row >= 0 && row < getRowCount()) {
                    toggle(row);
                }
            }
        });
    }

    void showAsCards() {
        setRowHeight(ROW_HEIGHT);
        setShowVerticalLines(false);
        setIntercellSpacing(new Dimension());
    }

    JButton openAll(String toolTip) {
        return fold("Expand all", Icons.DROPDOWN, toolTip, true);
    }

    JButton closeAll(String toolTip) {
        return fold("Collapse all", Icons.EXPAND, toolTip, false);
    }

    private JButton fold(String text, Icon icon, String toolTip, boolean open) {
        JButton button = new JButton(text, icon);
        button.setToolTipText(toolTip);
        button.addActionListener(e -> cards.setAllOpen(open));
        return button;
    }

    boolean isHead(int row) {
        return row >= 0 && cards.isHead(convertRowIndexToModel(row));
    }

    private boolean isOpen(int row) {
        return cards.isOpen(convertRowIndexToModel(row));
    }

    String key(int column) {
        return cards.columns().get(convertColumnIndexToModel(column)).key();
    }

    int indent(boolean head, int column) {
        return 0;
    }

    Color textColor(int row, int column) {
        return getForeground();
    }

    void paintHead(Graphics graphics, int row) {
    }

    private void toggle(int row) {
        int head = row;
        while (!isHead(head)) {
            head--;
        }
        int column = Math.max(0, getColumnModel().getSelectionModel().getLeadSelectionIndex());
        cards.toggle(convertRowIndexToModel(head));
        changeSelection(head, column, false, false);
        clearSelection();
        if (isOpen(head)) {
            int room = getParent() instanceof JViewport viewport ? viewport.getHeight() : getHeight();
            int end = head + 1;
            while (end < getRowCount() && !isHead(end) && (end - head) * ROW_HEIGHT < room) {
                end++;
            }
            scrollRectToVisible(new Rectangle(getVisibleRect().x, head * ROW_HEIGHT, 1,
                    Math.min((end - head) * ROW_HEIGHT, room)));
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Rectangle clip = graphics.getClipBounds();
        graphics.setColor(getBackground());
        graphics.fillRect(clip.x, clip.y, clip.width, clip.height);
        int first = clip.y / ROW_HEIGHT;
        int end = Math.min(getRowCount(), (clip.y + clip.height + ROW_HEIGHT - 1) / ROW_HEIGHT);
        paintCards(graphics, first, end);
        paintPointed(graphics, PointedRow.of(this));
        paintPointed(graphics, isFocusOwner() ? getSelectionModel().getLeadSelectionIndex() : -1);
        Graphics cells = graphics.create();
        getUI().paint(cells, this);
        cells.dispose();
        for (int row = first; row < end; row++) {
            if (isHead(row)) {
                paintHead(graphics, row);
                Icon chevron = isOpen(row) ? Icons.DROPDOWN : Icons.EXPAND;
                chevron.paintIcon(this, graphics, getWidth() - CARD_PADDING - chevron.getIconWidth(),
                        row * ROW_HEIGHT + (ROW_HEIGHT - chevron.getIconHeight()) / 2);
            }
        }
    }

    private void paintCards(Graphics graphics, int first, int end) {
        int row = first;
        while (row < end) {
            boolean head = isHead(row);
            int next = row + 1;
            while (next < end && !isHead(next)) {
                next++;
            }
            if (isOpen(row)) {
                boolean goesOn = next == end && next < getRowCount() && !isHead(next);
                int top = head ? row * ROW_HEIGHT + 1 : row * ROW_HEIGHT - Tile.ARC;
                int bottom = goesOn ? next * ROW_HEIGHT + Tile.ARC : next * ROW_HEIGHT - 1;
                Tile.paint(graphics, Tile.opened(this), 1, top, getWidth() - 2, bottom - top);
            }
            row = next;
        }
    }

    private void paintPointed(Graphics graphics, int row) {
        if (row < 0 || row >= getRowCount() || isHead(row) && isOpen(row)) {
            return;
        }
        int side = isHead(row) ? 1 : EDGE;
        Tile.paint(graphics, isHead(row) ? Tile.pointed(this) : Tile.pointedInOpened(this), side,
                row * ROW_HEIGHT + 1, getWidth() - 2 * side, ROW_HEIGHT - 2);
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component cell = super.prepareRenderer(renderer, row, column);
        if (cell instanceof JLabel label) {
            label.setBorder(padding(isHead(row), column));
            if (!isCellSelected(row, column)) {
                label.setBackground(getBackground());
                label.setForeground(textColor(row, column));
            }
        }
        return cell;
    }

    private Border padding(boolean head, int column) {
        return BorderFactory.createEmptyBorder(0, (column == 0 ? CARD_PADDING : CELL_PADDING) + indent(head, column),
                0, paddingAfter(column));
    }

    int paddingAfter(int column) {
        return column == getColumnCount() - 1 ? CHEVRON_SPACE : CELL_PADDING;
    }

    int widestCell(int column, int mostLines) {
        return widestCell(cards, column, mostLines);
    }

    private <L> int widestCell(CardTableModel<L> model, int column, int mostLines) {
        TableCellRenderer renderer = getCellRenderer(0, column);
        int modelColumn = convertColumnIndexToModel(column);
        return model.lines().stream().limit(mostLines).mapToInt(line -> {
            Component cell = renderer.getTableCellRendererComponent(this,
                    model.columns().get(modelColumn).getter().apply(line), false, false, 0, column);
            if (cell instanceof JLabel label) {
                label.setBorder(padding(model.isHead(line), column));
            }
            return cell.getPreferredSize().width;
        }).max().orElse(0);
    }
}
