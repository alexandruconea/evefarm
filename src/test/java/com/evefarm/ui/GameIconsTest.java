package com.evefarm.ui;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameIconsTest {

    private static final Path ICONS = Path.of("src/main/resources/icons");

    private static Properties names() throws IOException {
        Properties names = new Properties();
        try (Reader in = Files.newBufferedReader(ICONS.resolve("eve/icons.properties"))) {
            names.load(in);
        }
        return names;
    }

    private static Set<String> files(String folder, String ending) throws IOException {
        Path root = ICONS.resolve(folder);
        try (Stream<Path> files = Files.walk(root)) {
            return files.map(file -> root.relativize(file).toString().replace('\\', '/'))
                    .filter(name -> name.endsWith(ending))
                    .map(name -> name.substring(0, name.length() - ending.length()))
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static BufferedImage drawn(Icon icon) {
        BufferedImage picture = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return picture;
    }

    private static int[] pixels(BufferedImage picture) {
        return picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth());
    }

    private static int alpha(BufferedImage picture, int x, int y) {
        return picture.getRGB(x, y) >>> 24;
    }

    private static int[] rows(BufferedImage picture) {
        return IntStream.range(0, picture.getHeight()).map(y -> IntStream.range(0, picture.getWidth())
                .map(x -> alpha(picture, x, y)).sum()).filter(sum -> sum > 0).toArray();
    }

    private static int[] columns(BufferedImage picture) {
        return IntStream.range(0, picture.getWidth()).map(x -> IntStream.range(0, picture.getHeight())
                .map(y -> alpha(picture, x, y)).sum()).filter(sum -> sum > 0).toArray();
    }

    @Test
    void everyNameHasItsPictureAndNoPictureIsLeftOver() throws IOException {
        Set<String> named = names().values().stream().map(Object::toString)
                .collect(Collectors.toCollection(TreeSet::new));

        assertEquals(files("eve", ".png"), named);
    }

    @Test
    void everyIconOfTheAppHasOneInTheGame() throws IOException {
        Set<String> withoutOne = files("fontawesome", ".svg");
        withoutOne.removeAll(names().stringPropertyNames());

        assertEquals(Set.of(), withoutOne);
    }

    @Test
    void theOtherThemesKeepTheirIcons() throws IOException {
        for (String name : names().stringPropertyNames()) {
            assertFalse(GameIcons.draws(name, 10));
            assertFalse(GameIcons.draws(name, 16));
        }
    }

    @Nested
    @ExtendWith(NewEdenLook.class)
    class InNewEden {

        @Test
        void everyIconIsDrawnInEverySizeTheAppUses() throws IOException {
            for (String name : names().stringPropertyNames()) {
                for (int size : new int[]{12, 13, 14, 16, 18, 20, 32}) {
                    assertTrue(GameIcons.draws(name, size));
                    BufferedImage picture = new BufferedImage(size + 8, size + 8, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = picture.createGraphics();
                    GameIcons.paint(g, name, Color.WHITE, 4, 4, size);
                    g.dispose();
                    assertTrue(Math.max(rows(picture).length, columns(picture).length) >= size / 2,
                            name + " can hardly be seen at " + size);
                }
            }
        }

        @Test
        void aPictureOfTheRightSizeIsOnlyColored() throws IOException {
            BufferedImage ofTheGame = ImageIO.read(ICONS.resolve("eve/system/add_16px.png").toFile());
            BufferedImage drawn = drawn(FontAwesome.icon("plus", () -> Color.GREEN, 16));

            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    assertEquals(alpha(ofTheGame, x, y), alpha(drawn, x, y));
                    assertEquals(0, drawn.getRGB(x, y) & 0xFF00FF, "a white picture takes the color as it is");
                }
            }
        }

        @Test
        void aPictureKeepsOnlyAHintOfItsOwnShade() throws IOException {
            Set<Integer> shades = new TreeSet<>();
            for (String name : names().stringPropertyNames()) {
                BufferedImage picture = drawn(FontAwesome.icon("plus", name, () -> Color.WHITE, 32));
                for (int pixel : pixels(picture)) {
                    if (pixel >>> 24 == 255) {
                        shades.add(new Color(pixel).getGreen());
                    }
                }
            }
            assertEquals(255, Collections.max(shades));
            assertTrue(Collections.min(shades) >= 191, "every icon looks as bright as the text beside it");
            assertTrue(shades.size() > 10);
        }

        @Test
        void anIconCanBeFaint() {
            BufferedImage full = drawn(FontAwesome.icon("plus", () -> Color.WHITE, 16));
            BufferedImage faint = drawn(FontAwesome.icon("plus", () -> new Color(255, 255, 255, 51), 16));

            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    assertEquals(alpha(full, x, y) / 5, alpha(faint, x, y));
                }
            }
        }

        @Test
        void anIconThatCannotBeUsedIsDarkerThanTheOthers() {
            Color disabled = UIManager.getColor("Icons.disabled");
            for (int pixel : pixels(drawn(FontAwesome.disabled(FontAwesome.bar("map"))))) {
                assertTrue(pixel >>> 24 < 255 || new Color(pixel).getGreen() <= disabled.getGreen());
            }
            assertTrue(disabled.getGreen() < 0.7 * UIManager.getColor("TabbedPane.foreground").getGreen());
        }

        @Test
        void theSmallArrowsAreFilledTriangles() {
            int[] down = rows(drawn(Icons.DROPDOWN));
            int[] right = columns(drawn(Icons.EXPAND));

            for (int[] lines : new int[][]{down, right}) {
                assertTrue(lines.length >= 3 && lines.length <= 5);
                for (int line = 1; line < lines.length; line++) {
                    assertTrue(lines[line] < lines[line - 1], "every line is shorter than the one before");
                }
                assertTrue(lines[0] >= 5 * 255, "the longest line is filled from end to end");
            }
        }

        @Test
        void aSmallIconWithoutAnArrowKeepsItsDrawing() {
            assertFalse(GameIcons.draws("thumbtack", 11));
            assertTrue(rows(drawn(FontAwesome.icon("thumbtack", () -> Color.RED, 11))).length > 0);
        }

        @Test
        void aPageCanHaveAnIconOfTheGameThatNoOtherThemeHas() {
            assertTrue(rows(drawn(FontAwesome.menu("box", "assets"))).length > 0);
            assertFalse(Arrays.equals(columns(drawn(FontAwesome.menu("box"))),
                    columns(drawn(FontAwesome.menu("box", "assets")))));
        }
    }
}
