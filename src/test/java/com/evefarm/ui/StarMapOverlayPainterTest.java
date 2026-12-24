package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Names;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Place;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.NIYABAINEN;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.URLEN;
import static com.evefarm.model.StarMapFixture.system;
import static com.evefarm.ui.StarMapOverlayFixture.scene;
import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapOverlayPainterTest {

    private static final int WIDTH = 600;
    private static final int HEIGHT = 480;
    private static final int MIDDLE = 0;
    private static final int RIGHT = 1;
    private static final int LEFT = 2;
    private static final int BELOW = 3;
    private static final int FAR = 4;
    private static final String HOME = "The Forge";
    private static final String AWAY = "Domain";
    private static final Font FONT = new Font(Font.DIALOG, Font.PLAIN, 12);
    private static final StarMap MAP = new StarMap(List.of(
            system(1, "Middle", 0.9, "Home", HOME, 0, 0), system(2, "Right", 0.9, "Home", HOME, 2, 0),
            system(3, "Left", 0.4, "Away", AWAY, -2, 0), system(4, "Below", 0.9, "Home", HOME, 0, 2),
            system(5, "Far", 0.9, "Away", AWAY, -60, 0)),
            List.of(new StarMap.Gate(1, 2), new StarMap.Gate(1, 3), new StarMap.Gate(1, 4), new StarMap.Gate(3, 5)),
            List.of(new StarMap.Station(9, 2, "Station", null, null, Set.of())));

    private final StarMapOverlaySettings settings = settings();
    private StarMapOverlayPainter painter;

    StarMapOverlayPainterTest() {
        settings.choose(Names.NONE);
        for (Part part : List.of(Part.SYSTEM, Part.REGION, Part.WAY, Part.DANGER_AHEAD)) {
            settings.show(part, false);
        }
    }

    private BufferedImage paint(double pixels, List<Integer> way, Live live, Crew crew, Set<Integer> avoided) {
        BufferedImage image = new BufferedImage((int) (WIDTH * pixels), (int) (HEIGHT * pixels),
                BufferedImage.TYPE_INT_ARGB_PRE);
        painter = new StarMapOverlayPainter(scene(MAP, MIDDLE, way, live, crew, avoided, settings), settings,
                Size.LARGE, WIDTH, HEIGHT, FONT);
        painter.paint(image, pixels);
        return image;
    }

    private BufferedImage paint() {
        return paint(1, List.of(), Live.NONE, Crew.NOBODY, Set.of());
    }

    private Color at(BufferedImage image, double x, double y) {
        return new Color(image.getRGB((int) x, (int) y), true);
    }

    private Color of(BufferedImage image, int system, double across, double down) {
        return at(image, painter.x(system) + across, painter.y(system) + down);
    }

    private Map<Integer, Rectangle2D> names(StarMap map, List<Integer> way) {
        painter = new StarMapOverlayPainter(scene(map, 0, way, Live.NONE, Crew.NOBODY, Set.of(), settings), settings,
                Size.LARGE, WIDTH, HEIGHT, FONT);
        painter.paint(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE), 1);
        return painter.namesAt();
    }

    private static Color security(int system) {
        return StarMapOverlayScene.COLORS.security(MAP.system(system).security());
    }

    @ParameterizedTest
    @ValueSource(doubles = {1, 1.5, 2})
    void whereYouAreIsInTheMiddleAndTheOthersAroundIt(double pixels) {
        BufferedImage image = paint(pixels, List.of(), Live.NONE, Crew.NOBODY, Set.of());

        assertEquals(WIDTH / 2.0, painter.x(MIDDLE));
        assertEquals(HEIGHT / 2.0, painter.y(MIDDLE));
        assertEquals(WIDTH / 2.0 + 104, painter.x(RIGHT), 1);
        assertEquals(WIDTH / 2.0 - 104, painter.x(LEFT), 1);
        assertEquals(HEIGHT / 2.0 + 104, painter.y(BELOW), 1);
        for (int system : List.of(RIGHT, LEFT, BELOW)) {
            assertEquals(security(system), at(image, painter.x(system) * pixels, painter.y(system) * pixels));
        }
    }

    private StarMapOverlayPainter above(Live live, Crew crew, double... rows) {
        settings.show(Part.SYSTEM, true);
        List<StarSystem> systems = new ArrayList<>(List.of(system(1, "Middle", 0.9, "Home", HOME, 0, 0)));
        List<StarMap.Gate> gates = new ArrayList<>();
        for (double row : rows) {
            gates.add(new StarMap.Gate(systems.size(), systems.size() + 1));
            systems.add(system(systems.size() + 1, "Above", 0.9, "Home", HOME, 0, -row));
        }
        painter = new StarMapOverlayPainter(scene(new StarMap(systems, gates, List.of()), 0, List.of(), live, crew,
                Set.of(), settings), settings, Size.LARGE, WIDTH, HEIGHT, FONT);
        return painter;
    }

    private StarMapOverlayPainter above(double... rows) {
        return above(Live.NONE, Crew.NOBODY, rows);
    }

    @Test
    void theTextStandsRightAboveYouInTheMiddle() {
        Rectangle2D text = above(4).linesArea();

        assertEquals(HEIGHT / 2.0, painter.y(0));
        assertEquals(WIDTH / 2.0, text.getCenterX());
        assertEquals(Math.ceil(1.5 * 12 * 1.2) + 2, text.getHeight());
        assertEquals(HEIGHT / 2.0 - StarMapOverlayPainter.ME / 2.0 - 12, text.getMaxY());
    }

    @Test
    void theTextGoesAboveTheSystemsInItsPlace() {
        assertEquals(above(1).y(1) - painter.radius(1) - 12, painter.linesArea().getMaxY(), 0.01);
        assertEquals(above(1, 1.7).y(2) - painter.radius(2) - 12, painter.linesArea().getMaxY(), 0.01);
        assertTrue(above(1, 3).linesArea().getMinY() > painter.y(2) + painter.radius(2), "between the two");
    }

    @Test
    void aSystemThatHasFadedDoesNotSendTheTextAway() {
        above(0.8, 1.6, 2.4, 3.2, 3.6, 4.4);

        assertTrue(painter.strength(6) < 0.25);
        assertEquals(painter.y(5) - painter.radius(5) - 12, painter.linesArea().getMaxY(), 0.01);

        settings.show(Part.SOFT_EDGES, false);
        assertEquals(8, above(0.8, 1.6, 2.4, 3.2, 3.6, 4.4).linesTop());
    }

    @Test
    void theNamesNeedRoomUnderTheirSystems() {
        double alone = above(1.35).linesArea().getMaxY();
        settings.choose(Names.ALL);

        assertEquals(painter.y(1) - painter.radius(1) - 12, above(1.35).linesArea().getMaxY(), 0.01);
        assertTrue(alone > painter.linesArea().getMaxY());
    }

    @Test
    void portraitsAndLossesNeedRoomAboveTheirs() {
        Live live = new Live(Map.of(2L, new SystemKills(4, 0, 0)), Map.of(), Map.of(), List.of(), Map.of(), Map.of(),
                null, List.of());

        assertEquals(above(live, Crew.NOBODY, 1).y(1) - 24 - 12, painter.linesArea().getMaxY(), 0.01);
        assertEquals(above(Live.NONE, new Crew(1, Map.of(1, List.of(2L))), 1).firstPortrait(1, 1).getY()
                - StarMapOverlayPainter.OTHER / 2.0 - 12, painter.linesArea().getMaxY(), 0.01);
    }

    @Test
    void whereThereIsNoRoomTheTextIsAtTheTopWithNoSystemUnderIt() {
        above(0.8, 1.6, 2.4, 3.2, 3.9, 4.2);
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE);
        painter.paint(image, 1);

        assertEquals(8, painter.linesTop());
        assertEquals(security(MIDDLE), at(image, painter.x(1), painter.y(1)));
        assertTrue(painter.linesArea().contains(painter.x(6), painter.y(6)));
        assertNotEquals(security(MIDDLE), at(image, painter.x(6) - 3, painter.y(6)));
        assertEquals(0, painter.strength(6));
        assertTrue(painter.strength(1) > 0.9);
    }

    @Test
    void theStargatesUnderTheTextArePaler() {
        settings.show(Part.SYSTEM, true);
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        StarMap map = new StarMap(List.of(system(1, "          ", 0.9, "Home", HOME, 0, 0),
                system(2, "Left", 0.9, "Home", HOME, -1.9, -0.75), system(3, "Right", 0.9, "Home", HOME, 1.9, -0.75)),
                List.of(new StarMap.Gate(1, 2), new StarMap.Gate(2, 3)), List.of());
        painter = new StarMapOverlayPainter(scene(map, 0, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings),
                settings, Size.LARGE, WIDTH, HEIGHT, FONT);
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE);
        painter.paint(image, 1);

        Rectangle2D text = painter.linesArea();
        assertTrue(text.contains(text.getX() + 10, painter.y(1)));
        int under = at(image, text.getX() + 10, painter.y(1)).getAlpha();
        int beside = at(image, text.getX() - 30, painter.y(1)).getAlpha();
        assertTrue(under > 10 && under < beside / 2, under + " under it, " + beside + " beside it");
    }

    @Test
    void theTextAndTheNamesEachHaveTheirSize() {
        settings.show(Part.SYSTEM, true);
        settings.choose(Names.ALL);
        double name = names(MAP, List.of()).get(RIGHT).getHeight();
        double text = painter.linesArea().getHeight();

        settings.set(Size.LARGE, Dial.TEXT, 200);
        assertEquals(name, names(MAP, List.of()).get(RIGHT).getHeight());
        assertEquals(Math.ceil(2 * 1.5 * 12 * 1.2) + 2, painter.linesArea().getHeight());

        settings.set(Size.LARGE, Dial.TEXT, 100);
        settings.set(Amount.LETTERS, 200);
        assertTrue(names(MAP, List.of()).get(RIGHT).getHeight() > 1.7 * name);
        assertEquals(text, painter.linesArea().getHeight());
    }

    private static int[] written(BufferedImage image, int from, int to) {
        int[] ends = {image.getWidth(), 0};
        for (int y = from; y < to; y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) >>> 24 > 200) {
                    ends[0] = Math.min(ends[0], x);
                    ends[1] = Math.max(ends[1], x);
                }
            }
        }
        return ends;
    }

    @ParameterizedTest
    @CsvSource({"WITH_MAP, 0.5", "TOP, 0.5", "LEFT, 0", "BOTTOM_RIGHT, 1"})
    void theTextAloneLeansToItsSideOfTheScreen(Place place, double leaning) {
        settings.place(Size.LARGE, Piece.TEXT, place);
        settings.show(Part.SYSTEM, true);
        settings.show(Part.REGION, true);
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        StarMap map = new StarMap(List.of(system(1, "Middle", 0.9, "A Constellation With A Rather Long Name", HOME, 0,
                0)), List.of(), List.of());
        StarMapOverlayScene scene = scene(map, 0, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings);
        Dimension box = new StarMapOverlayPainter(scene, settings, Size.LARGE, WIDTH, HEIGHT, FONT).linesBox()
                .getSize();
        BufferedImage image = new BufferedImage(box.width, box.height, BufferedImage.TYPE_INT_ARGB_PRE);
        painter = new StarMapOverlayPainter(scene.onlyLines(), settings, Size.LARGE, box.width, box.height, FONT);
        painter.paint(image, 1);

        int below = (int) painter.linesTop() + 24;
        int[] title = written(image, 0, below);
        int[] region = written(image, below, box.height);
        int spare = region[1] - region[0] - (title[1] - title[0]);
        assertTrue(spare > 60, "the second is longer");
        assertEquals(region[0] + spare * leaning, title[0], 4);
        assertTrue(region[0] > 10 && region[1] < box.width - 10, "nothing is cut");
    }

    @ParameterizedTest
    @ValueSource(strings = {Font.DIALOG, Font.SERIF, Font.MONOSPACED})
    void aLongNameInTheTextGetsSmallerInsteadOfRunningOut(String font) {
        StarMap map = new StarMap(List.of(system(1, "A Name So Long That It Can Not Be Written In Such A Small Place",
                0.9, "Home", HOME, 0, 0)), List.of(), List.of());
        settings.show(Part.SYSTEM, true);
        settings.set(Size.SMALL, Dial.DARKNESS, 0);
        BufferedImage image = new BufferedImage(200, 150, BufferedImage.TYPE_INT_ARGB_PRE);

        new StarMapOverlayPainter(scene(map, 0, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings), settings,
                Size.SMALL, 200, 150, new Font(font, Font.PLAIN, 12)).paint(image, 1);

        for (int y = 0; y < 40; y++) {
            assertEquals(0, at(image, 5, y).getAlpha(), "on the left");
            assertEquals(0, at(image, 194, y).getAlpha(), "on the right");
        }
    }

    @Test
    void theZoomBringsThemCloserAndTheDotsCanGrow() {
        paint();
        double dot = painter.radius(RIGHT);
        settings.set(Size.LARGE, Dial.ZOOM, 150);
        settings.set(Amount.DOTS, 200);

        BufferedImage image = paint();

        assertEquals(WIDTH / 2.0 + 156, painter.x(RIGHT), 1);
        assertTrue(painter.radius(RIGHT) >= 2 * dot);
        assertEquals(security(RIGHT), of(image, RIGHT, painter.radius(RIGHT) - 2, 0));
    }

    @Test
    void theEdgesFadeOutUnlessYouWantThemStraight() {
        settings.set(Size.LARGE, Dial.DARKNESS, 100);
        BufferedImage soft = paint();
        assertEquals(0, at(soft, 1, 1).getAlpha());
        assertEquals(0, at(soft, WIDTH - 2, HEIGHT / 2.0).getAlpha());
        assertEquals(255, at(soft, WIDTH / 2.0, HEIGHT / 2.0).getAlpha());
        int halfway = at(soft, 46, HEIGHT / 2.0 + 30).getAlpha();
        assertTrue(halfway > 10 && halfway < 245, "fading: " + halfway);

        settings.show(Part.SOFT_EDGES, false);
        BufferedImage straight = paint();
        assertEquals(0, at(straight, 0, 0).getAlpha());
        assertEquals(255, at(straight, 2, HEIGHT / 2.0).getAlpha());
        assertEquals(255, at(straight, WIDTH - 3, HEIGHT / 2.0).getAlpha());
    }

    @Test
    void theGroundIsAsDarkAsYouChoose() {
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        assertEquals(0, at(paint(), WIDTH / 2.0, 60).getAlpha());

        settings.set(Size.LARGE, Dial.DARKNESS, 50);
        settings.show(Part.SOFT_EDGES, false);
        assertEquals(127, at(paint(), WIDTH / 2.0, 60).getAlpha());
    }

    @Test
    void aFrameGoesAround() {
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        assertEquals(0, at(paint(), 0, HEIGHT / 2.0).getAlpha());

        settings.show(Part.FRAME, true);
        assertTrue(at(paint(), 0, HEIGHT / 2.0).getAlpha() > 60);
    }

    @Test
    void theWayIsDrawnOverTheStargates() {
        Color gate = of(paint(), MIDDLE, 50, 0);

        settings.show(Part.WAY, true);
        BufferedImage image = paint(1, List.of(MIDDLE, RIGHT), Live.NONE, Crew.NOBODY, Set.of());

        assertEquals(StarMapOverlayScene.ACCENT, of(image, MIDDLE, 50, 0));
        assertNotEquals(StarMapOverlayScene.ACCENT, of(image, MIDDLE, -50, 0));
        assertNotEquals(StarMapOverlayScene.ACCENT, gate);
    }

    @Test
    void aGateToAnotherRegionIsDashed() {
        BufferedImage image = paint();
        Set<Color> inside = new HashSet<>();
        Set<Color> between = new HashSet<>();
        for (int step = 30; step < 60; step++) {
            inside.add(of(image, MIDDLE, step, 0));
            between.add(of(image, MIDDLE, -step, 0));
        }

        assertEquals(1, inside.size());
        assertTrue(between.size() > 1);
    }

    @Test
    void systemsFurtherAwayAreOnlyHintedAt() {
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        BufferedImage near = paint();
        assertEquals(security(FAR), of(near, FAR, 0, 0));
        assertTrue(painter.x(LEFT) - painter.x(FAR) < 2.5 * 52, "however far it is on the map");

        settings.set(Amount.JUMPS, 1);
        BufferedImage image = paint();
        assertFalse(scene(MAP, MIDDLE, List.of(), Live.NONE, Crew.NOBODY, Set.of(), settings).jumps()
                .containsKey(FAR));
        assertTrue(of(image, LEFT, -11, 0).getAlpha() > 40);
        assertEquals(0, new Color(image.getRGB(1, (int) painter.y(LEFT)), true).getAlpha());
    }

    @Test
    void aLineThatWouldBeTooLongOnlySaysWhereItLeads() {
        StarMap map = new StarMap(List.of(system(1, "Middle", 0.9, "Home", HOME, 0, 0),
                system(2, "Near", 0.9, "Home", HOME, 2.5, 0), system(3, "End", 0.9, "Home", HOME, 5, 0)),
                List.of(new StarMap.Gate(1, 2), new StarMap.Gate(2, 3), new StarMap.Gate(1, 3)), List.of());
        settings.choose(Names.ALL);

        assertEquals(Set.of(0, 1, 2), names(map, List.of()).keySet());
        assertEquals(Set.of(0, 2), painter.endsAt().keySet());
        assertTrue(painter.endsAt().get(2).getCenterX() < painter.x(1));
        assertTrue(painter.endsAt().get(0).getCenterX() > painter.x(1));

        settings.choose(Names.NONE);
        names(map, List.of());
        assertEquals(Set.of(), painter.endsAt().keySet());
    }

    @Test
    void lostShipsGlowAndAvoidedSystemsAreCrossedOut() {
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        Live live = new Live(Map.of(2L, new SystemKills(4, 0, 0)), Map.of(), Map.of(), List.of(),
                Map.of(), Map.of(), null, List.of());

        BufferedImage image = paint(1, List.of(), live, Crew.NOBODY, Set.of(BELOW));

        Color glow = of(image, RIGHT, 0, 14);
        assertTrue(glow.getAlpha() > 40 && glow.getRed() > glow.getBlue(), glow.toString());
        assertEquals(0, of(image, LEFT, 0, 14).getAlpha());
        assertEquals(StarMapOverlayScene.DANGER, of(image, BELOW, 0, 0));
        assertEquals(StarMapOverlayScene.DANGER, of(image, BELOW, 3, 3));
    }

    @Test
    void systemsWithStationsCanBeSquare() {
        settings.set(Amount.DOTS, 250);
        BufferedImage round = paint();
        double corner = painter.radius(RIGHT) * 0.85;
        assertNotEquals(security(RIGHT), of(round, RIGHT, corner, corner));

        settings.show(Part.STATIONS, true);
        BufferedImage square = paint();
        assertEquals(security(RIGHT), of(square, RIGHT, corner, corner));
        assertNotEquals(security(BELOW), of(square, BELOW, corner, corner));
    }

    @Test
    void theOthersAreAboveTheirSystemOrNextToYou() {
        paint();

        assertEquals(painter.x(RIGHT), painter.firstPortrait(RIGHT, 1).getX());
        assertEquals(painter.x(RIGHT) - StarMapOverlayPainter.STEP, painter.firstPortrait(RIGHT, 3).getX());
        assertTrue(painter.firstPortrait(RIGHT, 1).getY() + StarMapOverlayPainter.OTHER / 2 < painter.y(RIGHT));
        assertEquals(painter.middle(), painter.firstPortrait(MIDDLE, 2).getY());
        assertTrue(painter.firstPortrait(MIDDLE, 2).getX() >= WIDTH / 2.0 + StarMapOverlayPainter.ME / 2);
    }

    @Test
    void youChooseWhichSystemsAreNamed() {
        StarMap map = StarMapOverlayFixture.MAP;
        settings.show(Part.WAY, true);
        List<Integer> next = StarMapOverlayFixture.way(JITA, PERIMETER, NIYABAINEN);
        List<Integer> way = StarMapOverlayFixture.way(JITA, PERIMETER, AHBAZON);
        assertEquals(Set.of(), names(map, way).keySet());

        settings.choose(Names.NEAR);
        assertEquals(Set.copyOf(next), names(map, List.of()).keySet());
        assertEquals(Set.copyOf(StarMapOverlayFixture.way(JITA, PERIMETER, NIYABAINEN, AHBAZON)),
                names(map, way).keySet());

        settings.choose(Names.ALL);
        assertEquals(Set.copyOf(StarMapOverlayFixture.way(JITA, PERIMETER, NIYABAINEN, URLEN, AHBAZON, ASHAB, AMARR)),
                names(map, List.of()).keySet());
    }

    @Test
    void theFirstSystemOfTheNextRegionSaysWhichOneItIs() {
        StarMap map = new StarMap(List.of(system(1, "Middle", 0.9, "Home", HOME, 0, 0),
                system(2, "Door", 0.9, "Away", AWAY, 2, 0), system(3, "Inside", 0.9, "Away", AWAY, 4, 0),
                system(4, "Neighbor", 0.9, "Home", HOME, -2, 0)),
                List.of(new StarMap.Gate(1, 2), new StarMap.Gate(2, 3), new StarMap.Gate(1, 4)), List.of());
        settings.choose(Names.ALL);

        Map<Integer, Rectangle2D> names = names(map, List.of());
        assertTrue(names.get(1).getHeight() > 1.5 * names.get(2).getHeight());
        assertEquals(names.get(3).getHeight(), names.get(2).getHeight());

        settings.show(Part.NEXT_REGIONS, false);
        assertEquals(names.get(2).getHeight(), names(map, List.of()).get(1).getHeight());
    }

    @Test
    void namesKeepOffTheDotsAndEachOther() {
        List<StarSystem> systems = new ArrayList<>();
        for (int i = 0; i < 81; i++) {
            systems.add(system(i + 1, "Long Name " + i, 0.5, "Home", "Home",
                    i / 9 % 2 == 0 ? i % 9 : 8 - i % 9, i / 9));
        }
        List<StarMap.Gate> gates = new ArrayList<>();
        for (int i = 1; i < 81; i++) {
            gates.add(new StarMap.Gate(i, i + 1));
        }
        StarMap crowded = new StarMap(systems, gates, List.of());
        settings.choose(Names.ALL);
        settings.set(Amount.JUMPS, 30);
        painter = new StarMapOverlayPainter(scene(crowded, 40, List.of(), Live.NONE,
                new Crew(1, Map.of(41, List.of(2L, 3L), 40, List.of(4L))), Set.of(), settings), settings, Size.LARGE,
                WIDTH, HEIGHT, FONT);

        painter.paint(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE), 1);

        var names = painter.namesAt();
        assertTrue(names.containsKey(40));
        assertTrue(names.size() > 10, "only " + names.size());
        List<Integer> named = List.copyOf(names.keySet());
        for (int first = 0; first < named.size(); first++) {
            var room = names.get(named.get(first));
            for (int other : named.subList(first + 1, named.size())) {
                assertFalse(room.intersects(names.get(other)), named.get(first) + " and " + other);
            }
            for (int system = 0; system < 81; system++) {
                assertFalse(painter.strength(system) > 0 && room.contains(painter.x(system), painter.y(system)),
                        "a name over a dot");
            }
        }
    }

    @Test
    void theMessageGoesOnSeveralRowsWhenItIsLong() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        FontMetrics metrics = g.getFontMetrics(FONT);
        int most = metrics.stringWidth("Reading where she is");

        assertEquals(List.of("Reading where she is", "now and tomorrow"),
                StarMapOverlayPainter.wrap("Reading where she is now and tomorrow", metrics, most));
        assertEquals(List.of("Reading"), StarMapOverlayPainter.wrap("Reading", metrics, 1));
        g.dispose();
    }

    @Test
    void aMessageIsWrittenInTheMiddle() {
        settings.set(Size.LARGE, Dial.DARKNESS, 0);
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB_PRE);

        new StarMapOverlayPainter(StarMapOverlayScene.saying("Opening the map..."), settings, Size.LARGE, WIDTH,
                HEIGHT, FONT).paint(image, 1);

        int written = 0;
        for (int x = 0; x < WIDTH; x++) {
            for (int y = 0; y < HEIGHT; y++) {
                if (at(image, x, y).getAlpha() > 0) {
                    assertTrue(Math.abs(x - WIDTH / 2) < WIDTH / 3 && Math.abs(y - HEIGHT / 2) < 30, x + "," + y);
                    written++;
                }
            }
        }
        assertTrue(written > 100);
    }
}
