package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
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
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
        camera.flyTo(0, 0, scale);
        camera.finish();
        return new StarMapPainter(new Scene(map, look, List.of(), Set.of(), inRange, selected, -1, Set.of(),
                List.of(LEGEND)), camera, component);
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
            new StarMapPainter(new Scene(newEden, security, List.of(), Set.of(), null, -1, hovered, Set.of(),
                    List.of()), camera, component).paint(picture, 1);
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
}
