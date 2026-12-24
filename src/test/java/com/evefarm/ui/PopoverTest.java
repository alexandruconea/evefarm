package com.evefarm.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PopoverTest {

    private final JRootPane window = new JRootPane();
    private final JButton button = new JButton("Avoid");
    private final JButton elsewhere = new JButton("Elsewhere");
    private final JPanel content = new JPanel();
    private Popover menu;

    @BeforeEach
    void setUp() throws Exception {
        onScreen(() -> {
            window.setSize(600, 400);
            window.getLayeredPane().setSize(600, 400);
            window.getContentPane().setLayout(null);
            window.getContentPane().setSize(600, 400);
            window.getContentPane().add(button);
            window.getContentPane().add(elsewhere);
            button.setBounds(100, 20, 80, 30);
            elsewhere.setBounds(10, 300, 80, 30);
            content.setPreferredSize(new Dimension(200, 150));
            menu = new Popover(button, content);
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void press(Component component) {
        component.dispatchEvent(new MouseEvent(component, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 5, 1, false,
                MouseEvent.BUTTON1));
    }

    @Test
    void itOpensUnderItsButtonAndTheButtonClosesIt() throws Exception {
        onScreen(() -> {
            menu.toggle();
            assertTrue(menu.isOpen());
            assertEquals(50, menu.getY());
            assertTrue(menu.getX() <= 100 && menu.getX() > 90);
            assertTrue(menu.getWidth() > 200 && menu.getHeight() > 150);

            menu.toggle();
            assertFalse(menu.isOpen());
        });
    }

    @Test
    void itStaysInsideTheWindowAndFollowsItsContent() throws Exception {
        onScreen(() -> {
            button.setLocation(560, 20);
            content.setPreferredSize(new Dimension(200, 900));
            menu.toggle();
            Rectangle area = menu.getBounds();
            assertTrue(area.x + area.width < 600 && area.y + area.height < 400, area::toString);

            content.setPreferredSize(new Dimension(120, 60));
            content.revalidate();
            menu.doLayout();
            assertTrue(menu.getWidth() < area.width && menu.getHeight() < 100);
            assertTrue(menu.getX() + menu.getWidth() < 600);
        });
    }

    @Test
    void aPressOutsideOrTheEscapeKeyClosesIt() throws Exception {
        onScreen(() -> {
            menu.toggle();
            press(content);
            press(button);
            assertTrue(menu.isOpen());
            press(elsewhere);
            assertFalse(menu.isOpen());

            menu.toggle();
            Object action = menu.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                    .get(KeyStroke.getKeyStroke("ESCAPE"));
            menu.getActionMap().get(action).actionPerformed(null);
            assertFalse(menu.isOpen());
        });
    }

    @Test
    void itClosesWhenItsPageIsLeft() throws Exception {
        onScreen(() -> {
            menu.toggle();
            button.dispatchEvent(new HierarchyEvent(button, HierarchyEvent.HIERARCHY_CHANGED, button,
                    button.getParent(), HierarchyEvent.SHOWING_CHANGED));
            assertFalse(menu.isOpen());
        });
    }
}
