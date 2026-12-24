package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.model.WormholeFixture;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapPainter.Scene;
import com.evefarm.ui.StarMapPainter.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapPainterTest {

    private static final int WIDTH = 800;
    private static final int HEIGHT = 500;
    private static final int SIDE = 24;
    private static final Rectangle LEGEND = new Rectangle(10, 460, 180, 30);

    private final StarMap map = crowded();
    private final StarMapLook look = StarMapLook.of(StarMapLayer.SECURITY, map, Live.NONE, MyData.NONE,
            StarMapColors.ofTheme());
    private final StarMapCamera camera = new StarMapCamera();
    private final JPanel component = new JPanel();

    StarMapPainterTest() {
        component.setSize(WIDTH, HEIGHT);
        camera.resize(WIDTH, HEIGHT);
        camera.world(map.width(), map.height());
    }

    private static StarMap crowded() {
        List<StarSystem> systems = new ArrayList<>();
        for (int i = 0; i < SIDE * SIDE; i++) {
            int column = i % SIDE;
            int row = i / SIDE;
            String region = "Region " + column / 6 + row / 6;
            systems.add(system(i + 1, "Long System Name " + i, i % 11 / 10.0, region, region, column, row));
        }
        return new StarMap(systems, List.of(), List.of());
    }

    private StarMapPainter painter(double scale, int selected) {
        return painter(scale, selected, null);
    }

    private StarMapPainter painter(double scale, int selected, BitSet inRange) {
        return painter(scale, List.of(), selected, inRange);
    }

    private StarMapPainter painter(double scale, List<Integer> jumps, int selected, BitSet inRange) {
        camera.flyTo(0, 0, scale);
        camera.finish();
        return new StarMapPainter(new Scene(map, look, List.of(), jumps, jumps, List.of(), Way.NONE, Set.of(),
                Shortcuts.NONE, inRange, selected, -1, Set.of(), List.of(LEGEND)), camera, component);
    }

    @ParameterizedTest
    @ValueSource(doubles = {16, 24, 31, 50, 90, 150})
    void noNameCoversAnotherOneOrTheLegend(double scale) {
        List<Text> texts = painter(scale, 100).texts();

        assertFalse(texts.isEmpty());
        for (int first = 0; first < texts.size(); first++) {
            Text name = texts.get(first);
            assertFalse(name.room().intersects(LEGEND), name.text());
            for (Text other : texts.subList(first + 1, texts.size())) {
                assertFalse(name.room().intersects(other.room()), name.text() + " and " + other.text());
            }
        }
    }

    @Test
    void theSelectedSystemIsNamedEvenWhenTheOthersAreTooSmallForNames() {
        int selected = SIDE * SIDE / 2 + SIDE / 2;

        List<Text> names = painter(16, selected).texts().stream()
                .filter(name -> name.text().startsWith("Long")).toList();

        assertEquals(List.of(map.system(selected).name()), names.stream().map(Text::text).toList());
        double ring = StarMapPainter.radius(look, 16, selected) + StarMapPainter.SELECTED_RING;
        assertTrue(names.getFirst().area().getMinY() > camera.screenY(map.y(selected)) + ring);
    }

    @ParameterizedTest
    @ValueSource(doubles = {1, 1.5, 2})
    void systemsArePaintedInTheirColorAtAnyScreenDensity(double pixels) {
        StarMapPainter painter = painter(60, -1);
        BufferedImage picture = new BufferedImage((int) (WIDTH * pixels), (int) (HEIGHT * pixels),
                BufferedImage.TYPE_INT_RGB);

        painter.paint(picture, pixels);

        int seen = 0;
        for (int i = 0; i < map.size(); i++) {
            double x = camera.screenX(map.x(i));
            double y = camera.screenY(map.y(i));
            if (x > 0 && y > 0 && x < WIDTH && y < HEIGHT) {
                assertEquals(look.fill(i), new Color(picture.getRGB((int) (x * pixels), (int) (y * pixels))),
                        map.system(i).name() + " at " + x + ", " + y);
                seen++;
            }
        }
        assertTrue(seen > 50, "saw " + seen);
        for (int y = 0; y < picture.getHeight(); y++) {
            assertNotEquals(Color.BLACK, new Color(picture.getRGB(0, y)), "row " + y + " was left out");
        }
    }

    @Test
    void theJumpRangeIsARingAroundItsSystemsAndEverySystemKeepsItsColor() {
        Rectangle middle = new Rectangle(200, 150, 400, 200);
        String name = painter(60, -1).texts().stream().filter(text -> middle.contains(text.area())).map(Text::text)
                .filter(text -> text.startsWith("Long")).findFirst().orElseThrow();
        int near = map.indexOf(map.find(name).orElseThrow().id());
        BitSet inRange = new BitSet();
        inRange.set(near);
        StarMapPainter painter = painter(60, -1, inRange);
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);

        painter.paint(picture, 1);

        int ink = StarMapColors.ofTheme().foreground().getRed();
        List<Integer> ringed = new ArrayList<>();
        for (int i = 0; i < map.size(); i++) {
            double x = camera.screenX(map.x(i));
            double y = camera.screenY(map.y(i));
            double ring = StarMapPainter.radius(look, 60, i) + 4;
            if (x > 0 && y > 0 && x + ring < WIDTH && y < HEIGHT) {
                assertEquals(look.fill(i), new Color(picture.getRGB((int) x, (int) y)), map.system(i).name());
                if (Math.abs(new Color(picture.getRGB((int) (x + ring), (int) y)).getRed() - ink) < 60) {
                    ringed.add(i);
                }
            }
        }
        assertEquals(List.of(near), ringed);
        double ring = StarMapPainter.radius(look, 60, near) + 4;
        Text placed = painter.texts().stream().filter(text -> text.text().equals(name)).findFirst().orElseThrow();
        assertTrue(placed.area().getMinY() > camera.screenY(map.y(near)) + ring);
    }

    private static boolean isAccent(BufferedImage picture, double x, double y) {
        return isColor(picture, x, y, StarMapColors.ofTheme().accent());
    }

    private static boolean isColor(BufferedImage picture, double x, double y, Color wanted) {
        Color color = new Color(picture.getRGB((int) Math.round(x), (int) Math.round(y)));
        return Math.abs(color.getRed() - wanted.getRed()) + Math.abs(color.getGreen() - wanted.getGreen())
                + Math.abs(color.getBlue() - wanted.getBlue()) < 60;
    }

    @Test
    void jumpsAreArcsBetweenStopsThatKeepTheirColor() {
        StarMap two = new StarMap(List.of(system(1, "A", 0.4, "West", "West", 0, 0),
                system(2, "B", -0.2, "East", "East", 3, 0)), List.of(), List.of());
        StarMapLook security = StarMapLook.of(StarMapLayer.SECURITY, two, Live.NONE, MyData.NONE,
                StarMapColors.ofTheme());
        camera.world(two.width(), two.height());
        camera.flyTo(two.x(0), two.y(0), 60);
        camera.finish();
        List<Integer> stops = List.of(0, 1);
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);

        new StarMapPainter(new Scene(two, security, List.of(), stops, stops, List.of(), Way.NONE, Set.of(),
                Shortcuts.NONE, null, -1, -1, Set.of(), List.of()), camera, component).paint(picture, 1);

        double from = camera.screenX(two.x(0));
        double to = camera.screenX(two.x(1));
        double height = camera.screenY(two.y(0));
        double top = height - StarMapPainter.ARCH * (to - from) / 2;
        assertTrue(isAccent(picture, (from + to) / 2, top) || isAccent(picture, (from + to) / 2, top - 1));
        assertFalse(isAccent(picture, (from + to) / 2, height));
        for (int stop : stops) {
            double x = camera.screenX(two.x(stop));
            assertEquals(security.fill(stop), new Color(picture.getRGB((int) x, (int) height)));
            double ring = StarMapPainter.radius(security, 60, stop) + StarMapPainter.STOP_RING;
            assertTrue(isAccent(picture, Math.floor(x - ring), height));
        }
    }

    @Test
    void theOtherWaysAreFaintUntilYouPointAtThem() {
        StarMap three = new StarMap(List.of(system(1, "A", 0.4, "West", "West", 0, 0),
                system(2, "B", -0.2, "East", "East", 3, 0), system(3, "C", -0.2, "East", "East", 0, 2)),
                List.of(), List.of());
        StarMapLook security = StarMapLook.of(StarMapLayer.SECURITY, three, Live.NONE, MyData.NONE,
                StarMapColors.ofTheme());
        camera.world(three.width(), three.height());
        camera.flyTo(three.x(0), three.y(0), 60);
        camera.finish();
        Way other = new Way(List.of(0, 1), List.of(1, 2));
        double from = camera.screenX(three.x(0));
        double to = camera.screenX(three.x(1));
        double height = camera.screenY(three.y(0));
        double top = height - StarMapPainter.ARCH * (to - from) / 2;
        double middle = (from + to) / 2;
        double ring = to + StarMapPainter.radius(security, 60, 1) + StarMapPainter.STOP_RING;
        Color faint = StarMapColors.ofTheme().faded(StarMapColors.ofTheme().accent(), 0.5);

        BufferedImage resting = paint(three, security, other, Way.NONE);
        assertTrue(isColor(resting, middle, top, faint) || isColor(resting, middle, top - 1, faint));
        assertTrue(isColor(resting, Math.floor(ring), height, faint));
        assertTrue(isColor(resting, middle, (height + camera.screenY(three.y(2))) / 2, faint));

        BufferedImage pointed = paint(three, security, other, other);
        assertTrue(isAccent(pointed, middle, top) || isAccent(pointed, middle, top - 1));
        assertTrue(isAccent(pointed, Math.floor(ring), height));
        for (BufferedImage picture : List.of(resting, pointed)) {
            assertEquals(security.fill(1), new Color(picture.getRGB((int) to, (int) height)));
        }
    }

    private BufferedImage paint(StarMap painted, StarMapLook security, Way other, Way pointed) {
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        new StarMapPainter(new Scene(painted, security, List.of(), List.of(), List.of(), List.of(other), pointed,
                Set.of(), Shortcuts.NONE, null, -1, -1, Set.of(), List.of()), camera, component).paint(picture, 1);
        return picture;
    }

    @Test
    void theStopsOfAnotherWayAreNamedOnlyWhileYouPointAtIt() {
        int middle = SIDE * SIDE / 2 + SIDE / 2;
        Way other = new Way(List.of(middle, middle + 7), List.of(middle + 7));
        camera.flyTo(0, 0, 16);
        camera.finish();

        List<List<String>> names = Stream.of(Way.NONE, other).map(pointed -> new StarMapPainter(new Scene(map, look,
                List.of(), List.of(), List.of(), List.of(other), pointed, Set.of(), Shortcuts.NONE, null, -1,
                -1, Set.of(), List.of()), camera, component).texts().stream().map(Text::text)
                .filter(name -> name.startsWith("Long")).sorted().toList()).toList();

        assertEquals(List.of(List.of(), other.stops().stream().map(stop -> map.system(stop).name()).sorted()
                .toList()), names);
    }

    @Test
    void everyStopIsNamedEvenWhenTheOthersAreTooSmallForNames() {
        int middle = SIDE * SIDE / 2 + SIDE / 2;
        List<Integer> jumps = List.of(middle, middle + 7, middle + 7 * SIDE);

        List<String> names = painter(16, jumps, -1, null).texts().stream().map(Text::text)
                .filter(name -> name.startsWith("Long")).sorted().toList();

        assertEquals(jumps.stream().map(stop -> map.system(stop).name()).sorted().toList(), names);
    }

    @Test
    void theNameOfAStopGoesBesideItWhenThereIsNoRoomBelowOrAbove() {
        int stop = SIDE * SIDE / 2 + SIDE / 2;
        painter(16, -1);
        int x = (int) camera.screenX(map.x(stop));
        int y = (int) camera.screenY(map.y(stop));
        Rectangle below = new Rectangle(x - 2, y + 12, 4, 10);
        Rectangle above = new Rectangle(x - 2, y - 22, 4, 10);
        Rectangle right = new Rectangle(x + 40, y - 2, 4, 4);
        Rectangle left = new Rectangle(x - 44, y - 2, 4, 4);

        assertTrue(nameOf(stop, List.of(stop), List.of(below)).getMaxY() < y);
        assertTrue(nameOf(stop, List.of(stop), List.of(below, above)).getMinX() > x);
        assertTrue(nameOf(stop, List.of(stop), List.of(below, above, right)).getMaxX() < x);
        assertNull(nameOf(stop, List.of(stop), List.of(below, above, right, left)));
        assertNull(nameOf(stop, List.of(), List.of()));
    }

    private Rectangle2D nameOf(int system, List<Integer> stops, List<Rectangle> reserved) {
        return new StarMapPainter(new Scene(map, look, List.of(), List.of(), stops, List.of(), Way.NONE, Set.of(),
                Shortcuts.NONE, null, -1, -1, Set.of(), reserved), camera, component).texts().stream()
                .filter(text -> text.text().equals(map.system(system).name())).map(Text::area).findFirst()
                .orElse(null);
    }

    @Test
    void theLinksOfTheSystemUnderThePointerStandOutBehindTheNames() {
        StarMap newEden = StarMapFixture.newEden();
        int jita = newEden.indexOf(StarMapFixture.JITA);
        camera.world(newEden.width(), newEden.height());
        camera.flyTo(newEden.x(jita), newEden.y(jita), 60);
        camera.finish();
        StarMapLook security = StarMapLook.of(StarMapLayer.SECURITY, newEden, Live.NONE, MyData.NONE,
                StarMapColors.ofTheme());
        List<int[]> pictures = IntStream.of(-1, jita).mapToObj(hovered -> {
            BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            new StarMapPainter(new Scene(newEden, security, List.of(), List.of(), List.of(), List.of(), Way.NONE,
                    Set.of(), Shortcuts.NONE, null, -1, hovered, Set.of(), List.of()), camera, component)
                    .paint(picture, 1);
            return picture.getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
        }).toList();

        int[] plain = pictures.getFirst();
        int[] pointed = pictures.getLast();
        int[] changed = IntStream.range(0, plain.length).filter(i -> plain[i] != pointed[i]).toArray();
        assertTrue(changed.length > 100, "changed " + changed.length);
        assertTrue(IntStream.of(plain).filter(StarMapPainterTest::isInk).count() > 100);
        int highlight = StarMapColors.ofTheme().accent().getBlue();
        assertEquals(0, IntStream.of(changed).filter(i -> isInk(plain[i])
                && new Color(pointed[i]).getBlue() > highlight - 50).count(), "a link covers a name");
    }

    private static boolean isInk(int pixel) {
        Color color = new Color(pixel);
        return color.getRed() == color.getBlue() && color.getRed() < 100;
    }

    @Test
    void theNearestSystemIsFoundOnlyWithinReach() {
        painter(60, -1);
        double x = camera.screenX(map.x(300));
        double y = camera.screenY(map.y(300));

        assertEquals(300, StarMapPainter.nearest(map, camera, x + 5, y - 5, 14));
        assertEquals(-1, StarMapPainter.nearest(map, camera, x + 30, y + 30, 14));
    }

    private BufferedImage withWormhole(int selected, List<Integer> route, Shortcuts shortcuts) {
        StarMap newEden = StarMapFixture.newEden();
        StarMapLook security = StarMapLook.of(StarMapLayer.SECURITY, newEden, Live.NONE, MyData.NONE,
                StarMapColors.ofTheme());
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        new StarMapPainter(new Scene(newEden, security, route, List.of(), List.of(), List.of(), Way.NONE, Set.of(),
                shortcuts, null, selected, -1, Set.of(), List.of()), camera, component).paint(picture, 1);
        return picture;
    }

    private static int changed(BufferedImage before, BufferedImage after, double x, double y, int around) {
        int count = 0;
        for (int dx = -around; dx <= around; dx++) {
            for (int dy = -around; dy <= around; dy++) {
                count += before.getRGB((int) x + dx, (int) y + dy) == after.getRGB((int) x + dx, (int) y + dy) ? 0 : 1;
            }
        }
        return count;
    }

    @Test
    void wormholesHaveRingsAndTheirLinesShowOnlyForTheOpenSystemOrOnTheRoute() {
        StarMap newEden = StarMapFixture.newEden();
        Shortcuts shortcuts = Shortcuts.of(newEden, List.of(WormholeFixture.fromTurnur(StarMapFixture.NIYABAINEN,
                StarMapFixture.PERIMETER)));
        int hub = newEden.indexOf(StarMapFixture.NIYABAINEN);
        int end = newEden.indexOf(StarMapFixture.PERIMETER);
        camera.world(newEden.width(), newEden.height());
        camera.flyTo((newEden.x(hub) + newEden.x(end)) / 2, (newEden.y(hub) + newEden.y(end)) / 2, 60);
        camera.finish();
        BufferedImage plain = withWormhole(-1, List.of(), Shortcuts.NONE);
        BufferedImage rings = withWormhole(-1, List.of(), shortcuts);

        for (int system : new int[] {hub, end}) {
            assertTrue(changed(plain, rings, camera.screenX(newEden.x(system)), camera.screenY(newEden.y(system)),
                    14) > 20);
        }
        assertEquals(0, changed(plain, rings, WIDTH / 2.0, HEIGHT / 2.0, 3));
        assertTrue(changed(withWormhole(hub, List.of(), Shortcuts.NONE), withWormhole(hub, List.of(), shortcuts),
                WIDTH / 2.0, HEIGHT / 2.0, 6) > 5);
    }

    private static List<Integer> alongTheLine(BufferedImage before, BufferedImage after, StarMapCamera camera,
                                              StarMap map, int from, int to) {
        return IntStream.rangeClosed(30, 70).map(part -> changed(before, after,
                camera.screenX(map.x(from) + (map.x(to) - map.x(from)) * part / 100),
                camera.screenY(map.y(from) + (map.y(to) - map.y(from)) * part / 100), 0)).boxed().toList();
    }

    @Test
    void theRouteIsDashedWhereNoStargateLeadsAndTheEndsOfThatPartAreNamed() {
        StarMap newEden = StarMapFixture.newEden();
        int[] way = LongStream.of(StarMapFixture.JITA, StarMapFixture.PERIMETER, StarMapFixture.NIYABAINEN,
                StarMapFixture.URLEN).mapToInt(newEden::indexOf).toArray();
        camera.world(newEden.width(), newEden.height());
        camera.flyTo(newEden.x(way[1]), newEden.y(way[1]), 90);
        camera.finish();
        BufferedImage plain = withWormhole(-1, List.of(), Shortcuts.NONE);
        BufferedImage route = withWormhole(-1, IntStream.of(way).boxed().toList(), Shortcuts.NONE);

        List<Integer> stargate = alongTheLine(plain, route, camera, newEden, way[0], way[1]);
        List<Integer> hole = alongTheLine(plain, route, camera, newEden, way[1], way[2]);
        assertEquals(Set.of(1), Set.copyOf(stargate));
        int painted = Collections.frequency(hole, 1);
        assertTrue(painted > hole.size() / 3 && painted < hole.size() * 5 / 6, painted + " of " + hole.size());
    }

    @Test
    void theEndsOfAWormholeOnTheRouteAreNamedEvenWhenTheOthersAreTooSmallForNames() {
        int start = SIDE * SIDE / 2 + SIDE / 2;
        List<Integer> route = List.of(start, start + 1, start + 7, start + 8);
        camera.flyTo(0, 0, 16);
        camera.finish();

        Set<String> names = new StarMapPainter(new Scene(map, look, route, List.of(), List.of(), List.of(), Way.NONE,
                Set.of(), Shortcuts.NONE, null, -1, -1, Set.of(), List.of()), camera, component).texts().stream()
                .map(Text::text).collect(Collectors.toSet());

        assertTrue(names.containsAll(Stream.of(start + 1, start + 7).map(i -> map.system(i).name()).toList()),
                names.toString());
    }

    private static boolean hasColor(BufferedImage picture, double x, double y, Color color) {
        return IntStream.range(0, 31 * 31).anyMatch(i -> picture.getRGB((int) x + i % 31 - 15, (int) y + i / 31 - 15)
                == color.getRGB());
    }

    @Test
    void theraAndTurnurHaveTheirOwnColorsAndASystemConnectedToBothHasBoth() {
        StarMap newEden = StarMapFixture.newEden();
        StarMapColors colors = StarMapColors.ofTheme();
        Shortcuts shortcuts = Shortcuts.of(newEden, List.of(
                WormholeFixture.fromTurnur(StarMapFixture.NIYABAINEN, StarMapFixture.PERIMETER),
                WormholeFixture.fromThera(StarMapFixture.PERIMETER, "A", "B"),
                WormholeFixture.fromThera(StarMapFixture.JITA, "C", "D")));
        int perimeter = newEden.indexOf(StarMapFixture.PERIMETER);
        camera.world(newEden.width(), newEden.height());
        camera.flyTo(newEden.x(perimeter), newEden.y(perimeter), 90);
        camera.finish();
        BufferedImage picture = withWormhole(-1, List.of(), shortcuts);

        List<List<Boolean>> found = Stream.of(StarMapFixture.JITA, StarMapFixture.NIYABAINEN, StarMapFixture.PERIMETER)
                .map(newEden::indexOf).map(i -> Stream.of(StarMapColors.VIOLET, StarMapColors.ORANGE)
                        .map(hue -> hasColor(picture, camera.screenX(newEden.x(i)), camera.screenY(newEden.y(i)),
                                colors.hue(hue))).toList()).toList();
        assertEquals(List.of(List.of(true, false), List.of(false, true), List.of(true, true)), found);
    }
}
