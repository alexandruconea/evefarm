package com.evefarm.ui;

import com.evefarm.model.AssetRow;
import com.evefarm.model.AssetRow.Place;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssetsTableTest {

    private static final int WIDTH = 1300;
    private static final Place JITA = new Place(60003760L, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", 1531L);
    private static final Place HOME = new Place(1_035_466_617_946L, "Home Fortizar", null);

    private final AssetsTableModel assets = new AssetsTableModel();
    private final AssetCards cards = new AssetCards(assets);
    private final ItemIconService icons = mock(ItemIconService.class);
    private AssetsTable table;

    private static AssetRow asset(long itemId, String name, long quantity, Place place, double price) {
        return new AssetRow(itemId, 90_000_001L, "Hauler", (int) itemId, name, "Group", "Category", quantity, place,
                null, "Hangar", false, 0.01, price, price * quantity, false);
    }

    private static Icon square(Color color) {
        BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(color);
        graphics.fillRect(0, 0, 20, 20);
        graphics.dispose();
        return new ImageIcon(image);
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    @BeforeEach
    void setUp() throws Exception {
        when(icons.liveImage(any(), anyInt())).thenReturn(square(Color.GRAY));
        when(icons.liveImage(eq(EveImage.item(1531L)), anyInt())).thenReturn(square(Color.RED));
        onScreen(() -> {
            table = new AssetsTable(cards, icons);
            TableStyler.style(table);
            EveEntityCells.install(table, icons);
            table.showAsCards();
            assets.setRows(List.of(asset(1, "Rifter", 2, HOME, 500_000), asset(2, "Tritanium", 1_000, JITA, 5),
                    asset(3, "PLEX", 1, JITA, 5_000_000)));
            table.setSize(WIDTH, 400);
            table.doLayout();
        });
    }

    private Rectangle cell(int row) {
        return table.getCellRect(row, 1, true);
    }

    private BufferedImage picture() {
        BufferedImage picture = new BufferedImage(WIDTH, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.setClip(0, 0, WIDTH, 400);
        table.paint(graphics);
        graphics.dispose();
        return picture;
    }

    private boolean isWritten(BufferedImage picture, int row, int left, int right) {
        int background = table.getBackground().getRGB();
        for (int y = row * CardTable.ROW_HEIGHT + 8; y < (row + 1) * CardTable.ROW_HEIGHT - 8; y++) {
            for (int x = left; x < right; x++) {
                if (picture.getRGB(x, y) != background) {
                    return true;
                }
            }
        }
        return false;
    }

    private String hintAt(int row) {
        Rectangle place = cell(row);
        return table.getToolTipText(new MouseEvent(table, MouseEvent.MOUSE_MOVED, 0, 0, place.x + 5, place.y + 5, 0,
                false));
    }

    @Test
    void aClickOnAStationOpensItAndOnlyItsAssetsCanBeSelected() throws Exception {
        onScreen(() -> {
            Mouse.click(table, cell(0), 1);
            assertEquals(4, table.getRowCount());

            table.selectAll();
            assertArrayEquals(new int[]{1, 2}, table.getSelectedRows());
            assertFalse(table.isCellSelected(0, 1));
            assertTrue(table.isCellSelected(1, 1));

            Mouse.click(table, cell(0), 1);
            assertEquals(2, table.getRowCount());
        });
    }

    @Test
    void aStationShowsItsPictureItsNameAndItsSums() throws Exception {
        onScreen(() -> {
            BufferedImage picture = picture();

            assertEquals(Color.RED.getRGB(), picture.getRGB(CardTable.CARD_PADDING + 10, CardTable.ROW_HEIGHT / 2));
            assertTrue(isWritten(picture, 0, 40, 300), "the name of the station");
            assertTrue(isWritten(picture, 1, CardTable.CARD_PADDING, 30), "a pin when the kind of station is unknown");
            int end = table.getCellRect(0, column("totalValue"), true).x + table.getCellRect(0,
                    column("totalValue"), true).width;
            assertTrue(isWritten(picture, 0, end - 40, end), "what everything there is worth");
        });
    }

    private int column(String key) {
        for (int column = 0; column < table.getColumnCount(); column++) {
            if (table.key(column).equals(key)) {
                return column;
            }
        }
        throw new IllegalArgumentException(key);
    }

    @Test
    void theWholeNameIsAHintOnlyWhenItIsCut() throws Exception {
        onScreen(() -> {
            assertNull(hintAt(0));

            for (int column = 0; column < table.getColumnCount(); column++) {
                table.getColumnModel().getColumn(column).setPreferredWidth(20);
            }
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            table.setSize(20 * table.getColumnCount(), 400);
            table.doLayout();

            assertEquals(JITA.name(), hintAt(0));
        });
    }

    @Test
    void theColumnsAreAsWideAsTheAssetsOfTheClosedStationsNeed() throws Exception {
        onScreen(() -> {
            TableStyler.packColumns(table);
            int closed = table.getColumnModel().getColumn(column("item")).getPreferredWidth();
            cards.setAllOpen(true);
            TableStyler.packColumns(table);

            assertEquals(closed, table.getColumnModel().getColumn(column("item")).getPreferredWidth());
        });
    }
}
