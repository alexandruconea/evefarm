package com.evefarm.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.swing.JComponent;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@ExtendWith(NewEdenLook.class)
class StarMapOverlaySheetTest {

    private final JComponent view = new JComponent() {
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Color.GREEN);
            g.fillRect(10, 10, 20, 20);
        }
    };

    @Test
    void theGameIsSeenThroughItInEveryTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            root.setBackground(StarMapOverlaySheet.CLEAR);
            root.setContentPane(StarMapOverlaySheet.holding(view));
            view.setBounds(0, 0, 100, 80);

            BufferedImage picture = NewEdenLook.picture(root, 100, 80);

            assertEquals(Color.GREEN.getRGB(), picture.getRGB(15, 15));
            assertFalse(NewEdenLook.isPainted(picture, 50, 50));
            assertFalse(NewEdenLook.isPainted(picture, 1, 1));
        });
    }

    @Test
    void nothingIsOpenedBeforeItIsNeeded() {
        StarMapOverlaySheet sheet = new StarMapOverlaySheet(view);

        sheet.hide();
        sheet.raise();
        sheet.letClicksThrough(false);

        assertFalse(sheet.isShown());
        assertEquals(new Rectangle(), sheet.bounds());
    }
}
