package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.ui.StarMapOverlaySettings.Action;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Names;
import com.evefarm.ui.StarMapOverlaySettings.Notes;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Place;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import com.evefarm.ui.StarMapOverlaySettings.When;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.KeyStroke;
import java.awt.Point;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapOverlaySettingsTest {

    private static final KeyStroke F9 = KeyStroke.getKeyStroke("pressed F9");
    private static final KeyStroke ALT_M = KeyStroke.getKeyStroke("alt pressed M");

    private SettingsDao dao;
    private StarMapOverlaySettings settings;
    private int changes;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        dao = new SettingsDao(database);
        settings = new StarMapOverlaySettings(dao);
        settings.onChange(() -> changes++);
    }

    private StarMapOverlaySettings openedAgain() {
        settings.save();
        return new StarMapOverlaySettings(dao);
    }

    private String saved() {
        settings.save();
        return dao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, "");
    }

    @Test
    void atFirstItIsOffLargeAndInTheMiddle() {
        assertFalse(settings.isOn());
        assertEquals(Size.LARGE, settings.size());
        assertEquals(Place.MIDDLE, settings.place(Size.LARGE, Piece.MAP));
        assertEquals(Place.LEFT, settings.place(Size.SMALL, Piece.MAP));
        assertEquals(Place.WITH_MAP, settings.place(Size.LARGE, Piece.TEXT));
        assertEquals(Place.WITH_MAP, settings.place(Size.SMALL, Piece.TEXT));
        assertEquals(10, settings.get(Amount.JUMPS));
        assertEquals(Names.ALL, settings.names());
        assertEquals(Notes.NOTHING, settings.notes());
        assertEquals(When.ALWAYS, settings.when());
        assertEquals(Optional.empty(), settings.color());
        assertEquals(ALT_M, settings.keys(Action.SHOW));
        assertEquals(KeyStroke.getKeyStroke("alt shift pressed M"), settings.keys(Action.SIZE));
        assertNull(settings.keys(Action.ZOOM_IN));
        assertTrue(settings.shows(Part.WAY));
        assertFalse(settings.shows(Part.FRAME));
        assertEquals("", saved());
    }

    @Test
    void everythingYouChooseIsThereNextTime() {
        settings.turn(true);
        settings.choose(Size.SMALL);
        settings.set(Size.SMALL, Dial.ZOOM, 120);
        settings.set(Amount.LETTERS, 130);
        settings.show(Part.WAY, false);
        settings.choose(Names.NEAR);
        settings.choose(Notes.JUMPS);
        settings.choose(When.OVER_EVE);
        settings.color(StarMapLayer.SHIP_KILLS);
        settings.keys(Action.ZOOM_IN, F9);
        settings.keys(Action.SHOW, null);
        assertEquals(11, changes);

        StarMapOverlaySettings later = openedAgain();

        assertTrue(later.isOn());
        assertEquals(Size.SMALL, later.size());
        assertEquals(120, later.get(Size.SMALL, Dial.ZOOM));
        assertEquals(100, later.get(Size.LARGE, Dial.ZOOM));
        assertEquals(130, later.get(Amount.LETTERS));
        assertFalse(later.shows(Part.WAY));
        assertEquals(Names.NEAR, later.names());
        assertEquals(Notes.JUMPS, later.notes());
        assertEquals(When.OVER_EVE, later.when());
        assertEquals(Optional.of(StarMapLayer.SHIP_KILLS), later.color());
        assertEquals(F9, later.keys(Action.ZOOM_IN));
        assertNull(later.keys(Action.SHOW));
    }

    @Test
    void theMapAndTheTextEachHaveAPlaceForEachSize() {
        settings.place(Size.LARGE, Piece.MAP, Place.TOP_RIGHT);
        settings.place(Size.LARGE, Piece.TEXT, new Point(-20, 1_400));
        settings.place(Size.SMALL, Piece.TEXT, Place.BOTTOM);
        settings.place(Size.SMALL, Piece.MAP, new Point(1_020, -20));
        assertEquals(4, changes);

        StarMapOverlaySettings later = openedAgain();

        assertEquals(Place.TOP_RIGHT, later.place(Size.LARGE, Piece.MAP));
        assertEquals(new Point(980, 20), later.spot(Size.LARGE, Piece.MAP));
        assertEquals(Place.OWN, later.place(Size.LARGE, Piece.TEXT));
        assertEquals(new Point(0, 1_000), later.spot(Size.LARGE, Piece.TEXT));
        assertEquals(Place.BOTTOM, later.place(Size.SMALL, Piece.TEXT));
        assertEquals(new Point(1_000, 0), later.spot(Size.SMALL, Piece.MAP));

        later.place(Size.SMALL, Piece.MAP, Place.LEFT);
        later.place(Size.LARGE, Piece.TEXT, Place.WITH_MAP);
        later.place(Size.LARGE, Piece.MAP, Place.MIDDLE);
        later.place(Size.SMALL, Piece.TEXT, Place.WITH_MAP);
        later.save();
        assertEquals("", dao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, ""));
    }

    @Test
    void aSavedPlaceIsKeptOnTheScreen() {
        dao.set(SettingsDao.STAR_MAP_OVERLAY, "LARGE.MAP_PLACE=5000,7000\nSMALL.TEXT_PLACE=123,45");
        StarMapOverlaySettings later = new StarMapOverlaySettings(dao);

        assertEquals(new Point(1_000, 1_000), later.spot(Size.LARGE, Piece.MAP));
        assertEquals(new Point(123, 45), later.spot(Size.SMALL, Piece.TEXT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1,2,3", "-5,20", "12345,1", "NOWHERE", ""})
    void aPlaceThatCanNotBeReadIsAsAtFirst(String saved) {
        dao.set(SettingsDao.STAR_MAP_OVERLAY, "LARGE.MAP_PLACE=" + saved);

        assertEquals(Place.MIDDLE, new StarMapOverlaySettings(dao).place(Size.LARGE, Piece.MAP));
        assertEquals(new Point(500, 500), new StarMapOverlaySettings(dao).spot(Size.LARGE, Piece.MAP));
    }

    @Test
    void onlyWhatDiffersFromTheUsualIsSaved() {
        settings.set(Size.LARGE, Dial.WIDTH, 700);
        assertEquals("LARGE.WIDTH=700", saved());

        settings.set(Size.LARGE, Dial.WIDTH, 640);
        settings.color(null);
        settings.keys(Action.SHOW, ALT_M);
        assertEquals("", saved());
    }

    @Test
    void aChangeIsSavedByItselfALittleLater() throws Exception {
        settings.set(Size.LARGE, Dial.WIDTH, 700);
        settings.set(Size.LARGE, Dial.WIDTH, 720);
        assertEquals("", dao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, ""));

        Instant deadline = Instant.now().plusSeconds(10);
        while (dao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, "").isEmpty() && Instant.now().isBefore(deadline)) {
            Thread.sleep(20);
        }

        assertEquals("LARGE.WIDTH=720", dao.getOrDefault(SettingsDao.STAR_MAP_OVERLAY, ""));
    }

    @Test
    void theSameAgainIsNoChange() {
        settings.set(Size.LARGE, Dial.WIDTH, 640);
        settings.choose(Size.LARGE);
        settings.turn(false);
        assertEquals(0, changes);

        settings.set(Size.LARGE, Dial.WIDTH, 700);
        settings.set(Size.LARGE, Dial.WIDTH, 700);
        assertEquals(1, changes);
    }

    @Test
    void amountsStayWithinTheirEnds() {
        settings.set(Size.LARGE, Dial.OPACITY, 0);
        settings.set(Size.LARGE, Dial.ZOOM, 9_999);
        settings.set(Size.SMALL, Dial.ZOOM, -6);
        settings.set(Amount.JUMPS, 0);

        assertEquals(20, settings.get(Size.LARGE, Dial.OPACITY));
        assertEquals(250, settings.get(Size.LARGE, Dial.ZOOM));
        assertEquals(40, settings.get(Size.SMALL, Dial.ZOOM));
        assertEquals(1, settings.get(Amount.JUMPS));
    }

    @Test
    void whatCanNotBeReadIsAsAtFirst() {
        dao.set(SettingsDao.STAR_MAP_OVERLAY, "LARGE.WIDTH=wide\nLARGE.ZOOM=9999\nSize=HUGE\nnothing\nCOLOR=PINK\n"
                + "KEYS.SHOW=no such key\nON=true");

        StarMapOverlaySettings read = new StarMapOverlaySettings(dao);

        assertEquals(640, read.get(Size.LARGE, Dial.WIDTH));
        assertEquals(250, read.get(Size.LARGE, Dial.ZOOM));
        assertEquals(Size.LARGE, read.size());
        assertEquals(Optional.empty(), read.color());
        assertNull(read.keys(Action.SHOW));
        assertTrue(read.isOn());
    }

    @Test
    void keysChosenForSomethingElseAreTakenFromWhatHadThem() {
        settings.keys(Action.ZOOM_OUT, ALT_M);

        assertNull(settings.keys(Action.SHOW));
        assertEquals(ALT_M, settings.keys(Action.ZOOM_OUT));

        settings.keys(Action.ZOOM_IN, null);
        settings.keys(Action.SIZE, null);
        assertEquals(ALT_M, settings.keys(Action.ZOOM_OUT));
    }

    @Test
    void theDefaultsLeaveItOnAndAsLargeAsItWas() {
        settings.turn(true);
        settings.choose(Size.SMALL);
        settings.set(Size.SMALL, Dial.ZOOM, 120);
        settings.keys(Action.SHOW, F9);

        settings.reset();

        assertTrue(settings.isOn());
        assertEquals(Size.SMALL, settings.size());
        assertEquals(70, settings.get(Size.SMALL, Dial.ZOOM));
        assertEquals(ALT_M, settings.keys(Action.SHOW));
    }

    @Test
    void theOtherSizeOfEachIsTheOther() {
        assertEquals(Size.SMALL, Size.LARGE.other());
        assertEquals(Size.LARGE, Size.SMALL.other());
    }
}
