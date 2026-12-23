package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Point;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WrapFlowLayoutTest {

    @Test
    void whatDoesNotFitGoesToASecondLineThatIsCountedInTheHeight() {
        JPanel row = new JPanel(new WrapFlowLayout(6, 6));
        for (int i = 0; i < 3; i++) {
            JPanel part = new JPanel();
            part.setPreferredSize(new Dimension(120, 30));
            row.add(part);
        }

        assertEquals(new Dimension(384, 42), row.getPreferredSize(), "one line before it has a width");

        row.setSize(300, 100);
        row.doLayout();

        assertEquals(new Point(6, 42), row.getComponent(2).getLocation());
        assertEquals(78, row.getPreferredSize().height);
    }

    @Test
    void theSecondLineIsAskedForEveryTimeItIsNeeded() throws Exception {
        AtomicInteger asked = new AtomicInteger();
        JPanel row = new JPanel(new WrapFlowLayout(6, 6)) {
            @Override
            public void revalidate() {
                asked.incrementAndGet();
            }
        };
        for (int i = 0; i < 3; i++) {
            JPanel part = new JPanel();
            part.setPreferredSize(new Dimension(120, 30));
            row.add(part);
        }

        assertEquals(1, askedWhenLaidOut(row, asked, 300, 42));
        assertEquals(0, askedWhenLaidOut(row, asked, 300, 42), "asking once is enough when there is no more room");
        assertEquals(0, askedWhenLaidOut(row, asked, 300, 78));
        row.getComponent(2).setVisible(false);
        assertEquals(0, askedWhenLaidOut(row, asked, 300, 42));
        assertEquals(1, askedWhenLaidOut(row, asked, 200, 42), "the second line is needed again");
    }

    private static int askedWhenLaidOut(JPanel row, AtomicInteger asked, int width, int height) throws Exception {
        asked.set(0);
        row.setSize(width, height);
        row.doLayout();
        SwingUtilities.invokeAndWait(() -> { });
        return asked.get();
    }
}
