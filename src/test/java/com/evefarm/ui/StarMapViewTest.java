package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapFacts.Fact;
import com.evefarm.util.Platform;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapViewTest {

    private static final Point EMPTY_SPACE = new Point(5, 5);

    private final StarMap map = StarMapFixture.newEden();
    private final int jita = map.indexOf(JITA);
    private final int amarr = map.indexOf(AMARR);
    private final List<String> heard = new ArrayList<>();
    private StarMapView view;

    @BeforeEach
    void setUp() throws Exception {
        onScreen(() -> {
            view = new StarMapView(system -> List.of(new Fact("Held by", "CONCORD")), new StarMapView.Listener() {
                @Override
                public void selected(int system) {
                    heard.add("selected " + system);
                }

                @Override
                public void menuWanted(int system, int x, int y) {
                    heard.add("menu of " + system);
                }

                @Override
                public void wholeMapWanted() {
                    view.flyTo(StarMapCamera.Spot.WHOLE_MAP);
                }

                @Override
                public void backWanted() {
                    heard.add("back");
                }

                @Override
                public void forwardWanted() {
                    heard.add("forward");
                }
            });
            view.setSize(900, 600);
        });
    }

    private void open() throws Exception {
        onScreen(() -> {
            view.show(StarMapLook.of(StarMapLayer.SECURITY, map, Live.NONE, MyData.NONE, StarMapColors.ofTheme()),
                    map);
            paint();
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private BufferedImage paint() {
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.doLayout();
        view.printAll(g);
        g.dispose();
        return image;
    }

    private Point at(int system) {
        return new Point((int) Math.round(view.camera().screenX(map.x(system))),
                (int) Math.round(view.camera().screenY(map.y(system))));
    }

    private void mouse(int id, Point at, int button, int clicks, boolean popup) {
        int held = id == MouseEvent.MOUSE_DRAGGED ? InputEvent.BUTTON1_DOWN_MASK : 0;
        view.dispatchEvent(new MouseEvent(view, id, 0, held, at.x, at.y, at.x, at.y, clicks, popup,
                Math.min(button, MouseEvent.BUTTON3)) {
            @Override
            public int getButton() {
                return button;
            }
        });
    }

    private void click(Point at) {
        mouse(MouseEvent.MOUSE_PRESSED, at, MouseEvent.BUTTON1, 1, false);
        mouse(MouseEvent.MOUSE_RELEASED, at, MouseEvent.BUTTON1, 1, false);
    }

    @Test
    void aClickSelectsTheSystemUnderItAndOneInEmptySpaceSelectsNothing() throws Exception {
        open();

        onScreen(() -> {
            click(at(jita));
            click(EMPTY_SPACE);
        });

        assertEquals(List.of("selected " + jita, "selected -1"), heard);
    }

    @Test
    void draggingMovesTheMapWithoutSelectingAnything() throws Exception {
        open();

        onScreen(() -> {
            Point start = at(jita);
            Point end = new Point(start.x + 60, start.y + 40);
            double x = view.camera().worldX(end.x);
            mouse(MouseEvent.MOUSE_PRESSED, start, MouseEvent.BUTTON1, 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, new Point(start.x + 30, start.y + 20), MouseEvent.NOBUTTON, 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, end, MouseEvent.NOBUTTON, 1, false);
            mouse(MouseEvent.MOUSE_RELEASED, end, MouseEvent.BUTTON1, 1, false);
            assertTrue(view.camera().worldX(end.x) < x);
            assertEquals(end, at(jita));
        });

        assertEquals(List.of(), heard);
    }

    @Test
    void aSlowClickWithASmallTrembleOfTheHandIsStillAClick() throws Exception {
        open();

        onScreen(() -> {
            Point start = at(jita);
            mouse(MouseEvent.MOUSE_PRESSED, start, MouseEvent.BUTTON1, 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, new Point(start.x + 2, start.y + 1), MouseEvent.NOBUTTON, 0, false);
            mouse(MouseEvent.MOUSE_RELEASED, start, MouseEvent.BUTTON1, 0, false);
        });

        assertEquals(List.of("selected " + jita), heard);
    }

    @Test
    void theWheelZoomsWhereThePointerIs() throws Exception {
        open();

        onScreen(() -> {
            Point pointer = at(amarr);
            double before = view.camera().scale();
            double x = view.camera().worldX(pointer.x);
            double y = view.camera().worldY(pointer.y);
            view.dispatchEvent(new MouseWheelEvent(view, MouseEvent.MOUSE_WHEEL, 0, 0, pointer.x, pointer.y,
                    pointer.x, pointer.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1, -1.0));
            assertEquals(1.3 * before, view.camera().scale(), 1e-9);
            assertEquals(x, view.camera().worldX(pointer.x), 1e-9);
            assertEquals(y, view.camera().worldY(pointer.y), 1e-9);
        });
    }

    private void doubleClick(Point at) {
        click(at);
        secondClick(at);
    }

    private void secondClick(Point at) {
        mouse(MouseEvent.MOUSE_PRESSED, at, MouseEvent.BUTTON1, 2, false);
        mouse(MouseEvent.MOUSE_RELEASED, at, MouseEvent.BUTTON1, 2, false);
    }

    @Test
    void aDoubleClickInEmptySpaceZoomsInThere() throws Exception {
        open();

        onScreen(() -> {
            double before = view.camera().scale();
            double x = view.camera().worldX(EMPTY_SPACE.x);
            doubleClick(EMPTY_SPACE);
            assertEquals(1.8 * before, view.camera().scale(), 1e-9);
            assertEquals(x, view.camera().worldX(EMPTY_SPACE.x), 1e-9);

            doubleClick(at(jita));
            assertEquals(1.8 * before, view.camera().scale(), 1e-9);
        });
        assertEquals(List.of("selected -1", "selected " + jita), heard);
    }

    @Test
    void theSecondClickOfOneThatOpenedTheMapDoesNothing() throws Exception {
        open();

        onScreen(() -> {
            double before = view.camera().scale();
            secondClick(EMPTY_SPACE);
            click(EMPTY_SPACE);
            mouse(MouseEvent.MOUSE_EXITED, EMPTY_SPACE, MouseEvent.NOBUTTON, 0, false);
            secondClick(EMPTY_SPACE);
            assertEquals(before, view.camera().scale(), 1e-9);
        });
        assertEquals(List.of("selected -1"), heard);
    }

    @Test
    void aSystemIsSeenFromCloseButTheMapNeverZoomsOutForIt() throws Exception {
        open();

        onScreen(() -> {
            view.flyTo(new int[] {amarr});
            assertEquals(new Point(450, 300), at(amarr));
            assertEquals(StarMapView.CLOSE_UP, view.camera().scale(), 1e-9);

            view.camera().zoomAt(450, 300, 2);
            view.camera().finish();
            view.flyTo(new int[] {jita});
            assertEquals(new Point(450, 300), at(jita));
            assertEquals(2 * StarMapView.CLOSE_UP, view.camera().scale(), 1e-9);
        });
    }

    @Test
    void onScreenTheMapFliesFrameByFrameUntilItArrives() throws Exception {
        open();
        JPanel window = new JPanel(null) {
            @Override
            public boolean isShowing() {
                return true;
            }
        };
        Set<Double> scales = new TreeSet<>();
        onScreen(() -> {
            window.add(view);
            window.addNotify();
            view.flyTo(new int[] {amarr});
            assertTrue(view.camera().isMoving());
        });

        boolean[] moving = {true};
        Instant deadline = Instant.now().plusSeconds(10);
        while (moving[0] && Instant.now().isBefore(deadline)) {
            Thread.sleep(2);
            onScreen(() -> {
                scales.add(view.camera().scale());
                moving[0] = view.camera().isMoving();
            });
        }

        onScreen(() -> assertEquals(new Point(450, 300), at(amarr)));
        assertTrue(scales.size() > 5, scales::toString);
    }

    @Test
    void theRightButtonOpensTheMenuOfASystemOnly() throws Exception {
        open();

        onScreen(() -> {
            mouse(MouseEvent.MOUSE_PRESSED, at(jita), MouseEvent.BUTTON3, 1, true);
            mouse(MouseEvent.MOUSE_RELEASED, at(jita), MouseEvent.BUTTON3, 1, false);
            mouse(MouseEvent.MOUSE_PRESSED, EMPTY_SPACE, MouseEvent.BUTTON3, 1, true);
        });

        assertEquals(List.of("menu of " + jita), heard);
    }

    @Test
    void theButtonsOnTheSideOfTheMouseGoBackAndForward() throws Exception {
        open();

        onScreen(() -> {
            int back = Platform.isLinux() ? 6 : 4;
            for (int button : List.of(back, back + 1)) {
                mouse(MouseEvent.MOUSE_PRESSED, at(jita), button, 1, true);
                mouse(MouseEvent.MOUSE_RELEASED, at(jita), button, 1, false);
            }
        });

        assertEquals(List.of("back", "forward"), heard);
    }

    @Test
    void untilTheMapIsThereTheViewShowsAMessageInsteadOfTheButtons() throws Exception {
        onScreen(() -> {
            view.showMessage("Opening the map...");
            BufferedImage withMessage = paint();
            view.showMessage(" ");
            assertFalse(same(withMessage, paint()));
            assertFalse(zoomButtons().isVisible());
            click(new Point(450, 300));
        });
        assertEquals(List.of("selected -1"), heard);

        open();
        onScreen(() -> assertTrue(zoomButtons().isVisible()));
    }

    @Test
    void theZoomButtonsZoomAndBringTheWholeMapBack() throws Exception {
        open();

        onScreen(() -> {
            List<JButton> buttons = Arrays.stream(zoomButtons().getComponents()).map(JButton.class::cast).toList();
            double whole = view.camera().scale();
            buttons.get(0).doClick();
            assertEquals(1.8 * whole, view.camera().scale(), 1e-9);
            buttons.get(1).doClick();
            assertEquals(whole, view.camera().scale(), 1e-9);
            buttons.get(0).doClick();
            buttons.get(2).doClick();
            assertEquals(whole, view.camera().scale(), 1e-9);
        });
    }

    @Test
    void aRouteAnAvoidedSystemAndYourCharactersAreDrawnOnTheMap() throws Exception {
        open();

        onScreen(() -> {
            BufferedImage plain = paint();
            view.showRoute(List.of(jita, amarr), List.of(), List.of(), Set.of());
            BufferedImage withRoute = paint();
            assertFalse(same(plain, withRoute));
            view.showRoute(List.of(jita, amarr), List.of(), List.of(), Set.of(map.indexOf(StarMapFixture.AHBAZON)));
            BufferedImage withAvoided = paint();
            assertFalse(same(withRoute, withAvoided));
            view.showPilots(Map.of(jita, List.of(new StarMapView.Pilot("Trader", Swatch.dot(Color.RED)))));
            assertFalse(same(withAvoided, paint()));
            view.showPilots(Map.of());
            view.showRoute(List.of(), List.of(jita, amarr), List.of(jita, amarr), Set.of());
            BufferedImage withJumps = paint();
            assertFalse(same(plain, withJumps));
            view.showRoute(List.of(), List.of(), List.of(jita, amarr), Set.of());
            assertFalse(same(withJumps, paint()));
        });
    }

    @Test
    void pointingAtASystemShowsItsCardAndItsLinks() throws Exception {
        open();

        onScreen(() -> {
            BufferedImage plain = paint();
            Point ahbazon = at(map.indexOf(StarMapFixture.AHBAZON));
            Point perimeter = at(map.indexOf(StarMapFixture.PERIMETER));
            mouse(MouseEvent.MOUSE_MOVED, ahbazon, MouseEvent.NOBUTTON, 0, false);
            BufferedImage pointed = paint();
            assertFalse(same(plain, pointed));
            int linkX = (ahbazon.x + perimeter.x) / 2;
            int linkY = (ahbazon.y + perimeter.y) / 2;
            assertNotEquals(plain.getRGB(linkX, linkY), pointed.getRGB(linkX, linkY));
            mouse(MouseEvent.MOUSE_MOVED, EMPTY_SPACE, MouseEvent.NOBUTTON, 0, false);
            assertTrue(same(plain, paint()));
        });
    }

    private JPanel zoomButtons() {
        return (JPanel) view.getComponent(0);
    }

    private static boolean same(BufferedImage a, BufferedImage b) {
        return Arrays.equals(a.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth()),
                b.getRGB(0, 0, b.getWidth(), b.getHeight(), null, 0, b.getWidth()));
    }
}
