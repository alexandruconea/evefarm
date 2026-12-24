package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckRowsTest {

    private static List<String> shown(CheckRows rows) {
        return Arrays.stream(rows.getComponents()).filter(Tile.class::isInstance)
                .map(row -> ((JCheckBox) ((Container) row).getComponent(0)).getText()).toList();
    }

    @Test
    void theRowsAreTheBoxesGivenLastUnderEachOtherFromTheTop() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CheckRows rows = new CheckRows();
            rows.show(List.of(new JCheckBox("Old")));
            rows.show(List.of(new JCheckBox("Total"), new JCheckBox("Wallet")));
            rows.setSize(200, 400);
            rows.doLayout();

            assertEquals(List.of("Total", "Wallet"), shown(rows));
            Component total = rows.getComponent(0);
            Component wallet = rows.getComponent(1);
            assertEquals(0, total.getY());
            assertEquals(total.getHeight(), wallet.getY());
            assertEquals(List.of(200, 200), List.of(total.getWidth(), wallet.getWidth()));
            assertTrue(wallet.getY() + wallet.getHeight() < 200, "the room left stays under the rows");
        });
    }
}
