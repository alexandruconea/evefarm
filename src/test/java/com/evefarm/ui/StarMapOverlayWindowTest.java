package com.evefarm.ui;

import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Place;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayList;
import java.util.List;

import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.ui.StarMapOverlayFixture.scene;
import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static com.evefarm.ui.StarMapOverlayWindow.area;
import static com.evefarm.ui.StarMapOverlayWindow.dragged;
import static com.evefarm.ui.StarMapOverlayWindow.keep;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapOverlayWindowTest {

    private static final Rectangle SCREEN = new Rectangle(0, 0, 1000, 800);
    private static final Rectangle BESIDE = new Rectangle(1000, 0, 1000, 800);
    private static final Rectangle USUAL = new Rectangle(180, 80, 640, 640);

    private final StarMapOverlaySettings settings = settings();
    private final List<Sheet> sheets = new ArrayList<>();
    private final StarMapOverlayWindow window = new StarMapOverlayWindow(settings, (pilot, size) -> null, view -> {
        sheets.add(new Sheet(view));
        return sheets.getLast();
    }, () -> List.of(SCREEN, SCREEN, BESIDE));
    private boolean clicksPass = true;

    private final class Sheet extends StarMapOverlaySheet {

        private final StarMapOverlayView view;
        private Rectangle area = new Rectangle();
        private boolean shown;
        private boolean through = true;

        Sheet(StarMapOverlayView view) {
            super(view);
            this.view = view;
        }

        @Override
        boolean isShown() {
            return shown;
        }

        @Override
        Rectangle area() {
            return area;
        }

        @Override
        Rectangle bounds() {
            return area.intersection(SCREEN);
        }

        @Override
        boolean show(Rectangle wanted, Rectangle screen) {
            place(wanted, screen);
            shown = clicksPass;
            return shown;
        }

        @Override
        void place(Rectangle wanted, Rectangle screen) {
            area = wanted;
            view.setBounds(new Rectangle(wanted.getSize()));
        }

        @Override
        void hide() {
            shown = false;
        }

        @Override
        void letClicksThrough(boolean letThrough) {
            through = letThrough;
        }
    }

    private Sheet map() {
        return sheets.getFirst();
    }

    private Sheet text() {
        return sheets.getLast();
    }

    private boolean show() {
        return window.show(scene(JITA, List.of(), Live.NONE, Crew.NOBODY, settings));
    }

    private static void assertNear(Rectangle expected, Rectangle found) {
        assertEquals(expected.x, found.x, 1);
        assertEquals(expected.y, found.y, 1);
        assertEquals(expected.width, found.width, 1);
        assertEquals(expected.height, found.height, 1);
    }

    @Test
    void theSizeAndThePlaceArePartsOfTheScreen() {
        assertEquals(USUAL, area(SCREEN, settings, Size.LARGE));
        assertEquals(new Rectangle(15, 240, 240, 320), area(SCREEN, settings, Size.SMALL));

        settings.place(Size.LARGE, Piece.MAP, Place.BOTTOM_RIGHT);
        assertEquals(new Rectangle(352, 156, 640, 640), area(SCREEN, settings, Size.LARGE));
        assertEquals(new Rectangle(1352, 356, 640, 640),
                area(new Rectangle(1000, 200, 1000, 800), settings, Size.LARGE));
    }

    @Test
    void yourOwnPlaceIsTheOneOfItsMiddle() {
        settings.place(Size.LARGE, Piece.MAP, new Point(100, 1_000));

        assertEquals(new Rectangle(-220, 480, 640, 640), area(SCREEN, settings, Size.LARGE));
        assertEquals(new Rectangle(780, 680, 640, 640),
                area(new Rectangle(1000, 200, 1000, 800), settings, Size.LARGE));
    }

    @Test
    void itIsNeverTooSmallToRead() {
        assertEquals(new Rectangle(2, 75, 200, 150), area(new Rectangle(0, 0, 300, 300), settings, Size.SMALL));
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 640, 640", "360, 160, 640, 640", "200, 40, 400, 300", "0, 0, 1000, 800", "123, 77, 555, 444",
            "-200, -150, 640, 640", "700, 600, 500, 300"})
    void wherePutByHandThereItStays(int x, int y, int width, int height) {
        Rectangle put = new Rectangle(x, y, width, height);

        keep(put, SCREEN, settings, Size.LARGE);

        assertNear(put, area(SCREEN, settings, Size.LARGE));
        assertEquals(new Rectangle(15, 240, 240, 320), area(SCREEN, settings, Size.SMALL));
    }

    @Test
    void itsMiddleStaysOnTheScreen() {
        keep(new Rectangle(900, -300, 400, 200), SCREEN, settings, Size.LARGE);

        assertEquals(new Rectangle(800, -100, 400, 200), area(SCREEN, settings, Size.LARGE));
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 130, 120, 400, 300", "1, 0, 100, 100, 430, 300", "-1, 0, 130, 100, 370, 300",
            "0, 1, 100, 100, 400, 320", "0, -1, 100, 120, 400, 280", "1, 1, 100, 100, 430, 320",
            "-1, -1, 130, 120, 370, 280"})
    void theMiddleMovesItAndTheEdgesResizeIt(int across, int down, int x, int y, int width, int height) {
        assertEquals(new Rectangle(x, y, width, height),
                dragged(new Rectangle(100, 100, 400, 300), 30, 20, across, down));
    }

    @Test
    void theOppositeEdgeStaysWhereItIsWhenItCanNotGetSmaller() {
        Rectangle smallest = dragged(new Rectangle(100, 100, 400, 300), 900, 900, -1, -1);

        assertEquals(new Rectangle(300, 250, 200, 150), smallest);
        assertEquals(new Rectangle(100, 100, 200, 150),
                dragged(new Rectangle(100, 100, 400, 300), -900, -900, 1, 1));
    }

    @Test
    void nothingIsOpenedBeforeItIsNeeded() {
        StarMapOverlayWindow real = new StarMapOverlayWindow(settings, (pilot, size) -> null);

        real.hide();
        real.move(true);
        real.raise();
        real.leaveFree(null);

        assertFalse(real.isShown());
        assertEquals(new Rectangle(), real.bounds());
    }

    @Test
    void theTextIsPartOfTheMapUntilYouPutItElsewhere() {
        assertTrue(show());
        assertEquals(USUAL, map().area);
        assertFalse(text().shown);

        settings.place(Size.LARGE, Piece.TEXT, Place.BOTTOM_RIGHT);
        show();
        assertEquals(USUAL, map().area);
        assertTrue(text().shown);
        assertEquals(0.98 * (1000 - text().area.width), text().area.x, 1);
        assertEquals(0.98 * (800 - text().area.height), text().area.y, 1);

        settings.place(Size.LARGE, Piece.TEXT, Place.WITH_MAP);
        show();
        assertFalse(text().shown);
    }

    @Test
    void withoutLinesThereIsNoText() {
        settings.place(Size.LARGE, Piece.TEXT, Place.TOP);
        for (Part part : List.of(Part.SYSTEM, Part.REGION, Part.WAY, Part.DANGER_AHEAD)) {
            settings.show(part, false);
        }

        show();

        assertTrue(map().shown);
        assertFalse(text().shown);
    }

    @Test
    void theTextStaysOnTheScreenWhenItsMapHangsOverTheEdge() {
        settings.place(Size.LARGE, Piece.MAP, new Point(0, 0));

        show();

        assertEquals(new Rectangle(-320, -320, 640, 640), map().area);
        assertTrue(text().shown);
        assertEquals(new Point(0, 0), text().area.getLocation());
    }

    @Test
    void whatClicksCanNotPassIsNotShown() {
        settings.place(Size.LARGE, Piece.TEXT, Place.TOP);
        clicksPass = false;

        assertFalse(show());

        assertFalse(map().shown);
        assertFalse(text().shown);
        assertFalse(window.isShown());
    }

    @Test
    void whereTheyStandNowIsWhereTheyStayOnceTheyAreYourOwn() {
        show();
        assertEquals(new Point(500, 500), window.spot(Piece.MAP));
        window.move(true);
        Rectangle text = text().area;
        window.move(false);
        Point spot = window.spot(Piece.TEXT);
        assertEquals(500, spot.x, 1);

        settings.place(Size.LARGE, Piece.TEXT, spot);
        show();
        assertNear(text, text().area);
        assertEquals(spot, window.spot(Piece.TEXT));

        settings.place(Size.LARGE, Piece.MAP, Place.TOP_LEFT);
        show();
        Rectangle map = map().area;
        settings.place(Size.LARGE, Piece.MAP, window.spot(Piece.MAP));
        show();
        assertNear(map, map().area);
        assertEquals(spot, window.spot(Piece.TEXT));
    }

    private static void mouse(Component view, int event, int x, int y, int screenX, int screenY) {
        view.dispatchEvent(new MouseEvent(view, event, 0, 0, x, y, screenX, screenY, 1, false, MouseEvent.BUTTON1));
    }

    private static void press(Sheet sheet, int x, int y) {
        mouse(sheet.view, MouseEvent.MOUSE_PRESSED, x, y, sheet.area.x + x, sheet.area.y + y);
    }

    private static void drag(Sheet sheet, int screenX, int screenY) {
        mouse(sheet.view, MouseEvent.MOUSE_DRAGGED, 0, 0, screenX, screenY);
    }

    private static void drop(Sheet sheet) {
        mouse(sheet.view, MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0);
    }

    @Test
    void clicksReachItOnlyWhileYouMoveIt() {
        show();
        press(map(), 300, 300);
        drag(map(), 600, 600);
        drop(map());
        assertEquals(USUAL, map().area);

        window.move(true);
        assertFalse(map().through);
        assertFalse(text().through);
        assertTrue(text().shown, "it can be dragged by itself");
        assertEquals("Done", text(map().view.getComponent(0)));

        window.move(false);
        assertTrue(map().through);
        assertTrue(text().through);
        assertFalse(text().shown);
        assertEquals(0, map().view.getComponentCount());
        press(map(), 300, 300);
        drag(map(), 600, 600);
        assertEquals(USUAL, map().area);
    }

    private static String text(Component bar) {
        return ((JButton) ((JPanel) bar).getComponent(1)).getText();
    }

    @Test
    void theMapIsDraggedWithItsText() {
        show();
        window.move(true);
        Rectangle before = text().area;

        press(map(), 300, 300);
        drag(map(), 480 + 50, 380 - 30);
        assertEquals(new Rectangle(230, 50, 640, 640), map().area);
        assertEquals(new Rectangle(before.x + 50, before.y - 30, before.width, before.height), text().area);
        assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP), "not before you let go");

        drop(map());
        assertEquals(new Point(550, 463), settings.spot(Size.LARGE, Piece.MAP));
        assertNear(new Rectangle(230, 50, 640, 640), map().area);
        assertEquals(Place.WITH_MAP, settings.place(Size.LARGE, Piece.TEXT));
        drag(map(), 0, 0);
        assertNear(new Rectangle(230, 50, 640, 640), map().area);
    }

    @Test
    void theTextIsDraggedByItself() {
        show();
        window.move(true);
        Rectangle before = text().area;

        press(text(), 5, 5);
        drag(text(), before.x + 5 - 100, before.y + 5 + 200);
        drop(text());

        Rectangle put = new Rectangle(before.x - 100, before.y + 200, before.width, before.height);
        assertEquals(Place.OWN, settings.place(Size.LARGE, Piece.TEXT));
        assertNear(put, text().area);
        assertEquals(USUAL, map().area);
        assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP));

        press(map(), 300, 300);
        drag(map(), 530, 380);
        assertNear(put, text().area);
        drop(map());
        window.move(false);
        assertTrue(text().shown);
        assertNear(put, text().area);
    }

    @Test
    void aClickAloneMovesNothing() {
        show();
        window.move(true);

        press(map(), 300, 300);
        drop(map());
        press(text(), 5, 5);
        drop(text());

        assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP));
        assertEquals(Place.WITH_MAP, settings.place(Size.LARGE, Piece.TEXT));
    }

    @Test
    void theEdgesResizeOnlyTheMap() {
        show();
        window.move(true);

        press(map(), 5, 300);
        drag(map(), 185 - 90, 380);
        drop(map());

        assertNear(new Rectangle(90, 80, 730, 640), map().area);
        assertEquals(730, settings.get(Size.LARGE, Dial.WIDTH));
        assertEquals(800, settings.get(Size.LARGE, Dial.HEIGHT));
    }

    @Test
    void whatHappensMeanwhileDoesNotPutItBack() {
        show();
        window.move(true);
        press(map(), 300, 300);
        drag(map(), 530, 350);

        window.show(scene(PERIMETER, List.of(), Live.NONE, Crew.NOBODY, settings));

        assertEquals(new Rectangle(230, 50, 640, 640), map().area);
    }

    @Test
    void draggedToAnotherScreenItStaysThere() {
        settings.place(Size.LARGE, Piece.TEXT, Place.TOP_LEFT);
        show();
        window.move(true);

        press(map(), 300, 300);
        drag(map(), 480 + 1000, 380);
        drop(map());

        assertEquals(2, settings.get(Amount.SCREEN));
        assertNear(new Rectangle(1180, 80, 640, 640), map().area);
        assertTrue(text().area.x >= 1000, "the text goes with it");
    }

    @Test
    void theWheelIsForWhatIsUnderTheMouse() {
        show();
        window.move(true);

        turn(map().view, -2);
        turn(text().view, 1.5);

        assertEquals(112, settings.get(Size.LARGE, Dial.ZOOM));
        assertEquals(91, settings.get(Size.LARGE, Dial.TEXT));
    }

    private static void turn(Component view, double notches) {
        view.dispatchEvent(new MouseWheelEvent(view, MouseEvent.MOUSE_WHEEL, 0, 0, 100, 100, 100, 100, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, (int) notches, notches));
    }

    @ParameterizedTest
    @CsvSource({"300, 300, 13", "3, 300, 10", "637, 300, 11", "300, 3, 8", "300, 637, 9", "3, 3, 6", "637, 3, 7",
            "3, 637, 4", "637, 637, 5"})
    void theCursorSaysWhatWillHappen(int x, int y, int cursor) {
        show();
        window.move(true);

        mouse(map().view, MouseEvent.MOUSE_MOVED, x, y, 0, 0);
        mouse(text().view, MouseEvent.MOUSE_MOVED, 1, 1, 0, 0);

        assertEquals(cursor, map().view.getCursor().getType());
        assertEquals(Cursor.MOVE_CURSOR, text().view.getCursor().getType());
    }

    @Test
    void hiddenItIsNoLongerMovedByHand() {
        show();
        window.move(true);

        window.hide();
        assertFalse(map().shown);
        assertFalse(text().shown);
        assertTrue(map().through);

        show();
        assertFalse(text().shown);
    }
}
