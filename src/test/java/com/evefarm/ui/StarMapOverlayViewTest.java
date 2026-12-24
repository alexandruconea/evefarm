package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Names;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.system;
import static com.evefarm.ui.StarMapOverlayFixture.at;
import static com.evefarm.ui.StarMapOverlayFixture.scene;
import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StarMapOverlayViewTest {

    private static final int WIDTH = 600;
    private static final int HEIGHT = 480;
    private static final Color FACE = new Color(0x20C040);

    private final StarMapOverlaySettings settings = settings();
    private final List<Long> asked = new ArrayList<>();
    private StarMapOverlayView view;
    private boolean showing;

    @BeforeEach
    void setUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view = new StarMapOverlayView(settings, (pilot, size) -> {
                asked.add(pilot);
                return new Square(size);
            }) {
                @Override
                public boolean isShowing() {
                    return showing;
                }

                @Override
                public Point getLocationOnScreen() {
                    return new Point(1000, 100);
                }
            };
            view.setSize(WIDTH, HEIGHT);
        });
    }

    private record Square(int size) implements Icon {

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(FACE);
            g.fillRect(x, y, size, size);
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    private BufferedImage painted() {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        view.paint(g);
        g.dispose();
        return image;
    }

    private BufferedImage paint() throws Exception {
        BufferedImage[] image = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> image[0] = painted());
        return image[0];
    }

    private static Color color(BufferedImage image, int x, int y) {
        return new Color(image.getRGB(x, y), true);
    }

    private void show(long here, Crew crew) throws Exception {
        SwingUtilities.invokeAndWait(() -> view.show(scene(here, List.of(), Live.NONE, crew, settings)));
    }

    @Test
    void yourPortraitIsInTheMiddleOfTheMap() throws Exception {
        settings.set(Size.LARGE, Dial.OPACITY, 100);
        show(JITA, new Crew(7, Map.of(at(PERIMETER), List.of(8L, 9L), at(JITA), List.of(10L))));

        BufferedImage image = paint();

        assertEquals(FACE, color(image, WIDTH / 2, HEIGHT / 2));
        assertEquals(FACE, color(image, WIDTH / 2 + 29, HEIGHT / 2));
        assertEquals(List.of(7L, 8L, 9L, 10L), asked.stream().distinct().sorted().toList());
        assertEquals(0, color(image, 1, 1).getAlpha());
    }

    @Test
    void theOpacityIsForEverythingInIt() throws Exception {
        settings.set(Size.LARGE, Dial.OPACITY, 50);
        show(JITA, new Crew(7, Map.of()));

        assertTrue(color(paint(), WIDTH / 2, HEIGHT / 2).getAlpha() < 200);
    }

    @Test
    void aMessageHasNoPortrait() throws Exception {
        SwingUtilities.invokeAndWait(() -> view.show(StarMapOverlayScene.saying("Opening the map...")));

        paint();

        assertEquals(List.of(), asked);
    }

    @Test
    void itGlidesToTheNextSystemAndDrawsNothingAgainWhenNothingChanged() throws Exception {
        showing = true;
        show(JITA, Crew.NOBODY);
        SwingUtilities.invokeAndWait(() -> assertFalse(view.isGliding()));

        show(PERIMETER, Crew.NOBODY);
        SwingUtilities.invokeAndWait(() -> assertTrue(view.isGliding()));
        BufferedImage first = paint();
        waitUntilItStands();
        BufferedImage last = paint();

        assertNotEquals(color(first, WIDTH / 2 + 52, HEIGHT / 2), color(last, WIDTH / 2 + 52, HEIGHT / 2));
    }

    private void waitUntilItStands() throws Exception {
        for (int i = 0; i < 100 && gliding(); i++) {
            Thread.sleep(50);
        }
        assertFalse(gliding());
    }

    private boolean gliding() throws Exception {
        boolean[] gliding = new boolean[1];
        SwingUtilities.invokeAndWait(() -> gliding[0] = view.isGliding());
        return gliding[0];
    }

    private static int textTop(BufferedImage image) {
        return IntStream.range(0, HEIGHT).filter(y -> IntStream.range(WIDTH / 2 - 30, WIDTH / 2 + 30)
                .anyMatch(x -> color(image, x, y).equals(StarMapOverlayScene.INK))).findFirst().orElseThrow();
    }

    @Test
    void theTextGlidesToItsNewHeight() throws Exception {
        settings.set(Size.LARGE, Dial.OPACITY, 100);
        settings.choose(Names.NONE);
        settings.show(Part.REGION, false);
        StarMap map = new StarMap(List.of(system(1, "HHHH", 0.9, "Home", "The Forge", 0, 0),
                system(2, "HHHH", 0.9, "Home", "The Forge", 2, 0), system(3, "Above", 0.9, "Home", "The Forge", 2, -1)),
                List.of(new StarMap.Gate(1, 2), new StarMap.Gate(2, 3)), List.of());
        StarMapOverlayScene low = scene(map, 0, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings);
        StarMapOverlayScene high = scene(map, 1, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings);
        showing = true;
        SwingUtilities.invokeAndWait(() -> view.show(low));
        int before = textTop(paint());

        SwingUtilities.invokeAndWait(() -> {
            view.show(high);
            assertEquals(before, textTop(painted()), "it starts from where it was");
        });

        waitUntilItStands();
        assertTrue(textTop(paint()) < before - 30, "and ends above the system in its way");
    }

    @Test
    void whatYouChooseIsSeenAtOnce() throws Exception {
        settings.set(Size.LARGE, Dial.OPACITY, 100);
        show(JITA, Crew.NOBODY);
        assertEquals(0, color(paint(), 0, HEIGHT / 2).getAlpha());

        settings.show(Part.FRAME, true);

        assertTrue(color(paint(), 0, HEIGHT / 2).getAlpha() > 0);
    }

    @Test
    void whatIsNotVisibleDoesNotMove() throws Exception {
        show(JITA, Crew.NOBODY);
        show(PERIMETER, Crew.NOBODY);

        SwingUtilities.invokeAndWait(() -> assertFalse(view.isGliding()));
    }

    @Test
    void theSettingsWindowIsLeftFree() throws Exception {
        settings.set(Size.LARGE, Dial.DARKNESS, 100);
        show(JITA, Crew.NOBODY);
        Window above = mock(Window.class);
        when(above.isShowing()).thenReturn(true);
        when(above.getBounds()).thenReturn(new Rectangle(1200, 200, 100, 100));
        assertTrue(color(paint(), 250, 150).getAlpha() > 150);

        SwingUtilities.invokeAndWait(() -> view.leaveFree(above));
        BufferedImage image = paint();
        assertEquals(0, color(image, 250, 150).getAlpha());
        assertEquals(0, color(image, 201, 101).getAlpha());
        assertTrue(color(image, 310, 210).getAlpha() > 150);

        when(above.isShowing()).thenReturn(false);
        assertTrue(color(paint(), 250, 150).getAlpha() > 150);
    }

    @Test
    void whileYouMoveItAllOfItCanBeGrabbed() throws Exception {
        show(JITA, Crew.NOBODY);

        SwingUtilities.invokeAndWait(() -> view.move(true));
        BufferedImage image = paint();

        assertTrue(color(image, 3, 3).getAlpha() > 60);
        assertEquals(StarMapOverlayScene.ACCENT, color(image, 0, HEIGHT / 2));
        SwingUtilities.invokeAndWait(() -> view.move(false));
        assertEquals(0, color(paint(), 3, 3).getAlpha());
    }

    @Test
    void theBarIsInTheMiddleBelow() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel bar = new JPanel();
            bar.setPreferredSize(new Dimension(200, 30));
            view.add(bar);
            view.doLayout();
            assertEquals(new Rectangle(200, HEIGHT - 46, 200, 30), bar.getBounds());

            bar.setPreferredSize(new Dimension(2_000, 30));
            view.doLayout();
            assertEquals(new Rectangle(8, HEIGHT - 46, WIDTH - 16, 30), bar.getBounds());
        });
    }

    @Test
    void theBarKeepsOffTheTextAndOnTheScreen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel bar = new JPanel();
            bar.setPreferredSize(new Dimension(200, 30));
            view.add(bar);
            JPanel screen = new JPanel(null);
            screen.setSize(WIDTH, HEIGHT);
            screen.add(view);

            view.keepBarOff(new Rectangle(350, HEIGHT - 60, 300, 40));
            assertEquals(new Rectangle(200, 16, 200, 30), bar.getBounds());
            view.keepBarOff(new Rectangle(350, 16, 300, 40));
            assertEquals(new Rectangle(200, HEIGHT - 46, 200, 30), bar.getBounds());

            view.setLocation(-200, 100);
            view.doLayout();
            assertEquals(new Rectangle(300, HEIGHT - 146, 200, 30), bar.getBounds());
        });
    }
}
