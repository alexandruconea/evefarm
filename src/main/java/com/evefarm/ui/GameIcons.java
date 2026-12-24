package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.HiDPIUtils;

import javax.imageio.ImageIO;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

final class GameIcons {

    static final String IN_USE = "Icons.fromGame";

    private static final String FOLDER = "/icons/eve/";
    private static final int SMALL = 16;
    private static final int SMALLEST_SHOWN = 12;
    private static final int SHARPENED = 4;
    private static final int FAINT = 24;
    private static final int ARROW_WIDTH = 7;
    private static final double SHADE = 0.25;

    private static final Properties NAMES = names();
    private static final Map<String, Integer> ARROWS = Map.of(
            "chevron-down", SwingConstants.SOUTH, "chevron-right", SwingConstants.EAST);
    private static final Map<String, BufferedImage> ART = new ConcurrentHashMap<>();
    private static final Map<Look, BufferedImage> READY = new ConcurrentHashMap<>();

    private record Look(String name, int pixels, int color) {
    }

    static boolean draws(String name, int size) {
        return UIManager.getBoolean(IN_USE) && (isSmall(size) ? ARROWS : NAMES).containsKey(name);
    }

    static void paint(Graphics graphics, String name, Color color, int x, int y, int size) {
        if (isSmall(size)) {
            paintArrow((Graphics2D) graphics, ARROWS.get(name), color, x, y, size);
        } else {
            paintPicture((Graphics2D) graphics, name, color, x, y, size);
        }
    }

    private static boolean isSmall(int size) {
        return size < SMALLEST_SHOWN;
    }

    private static void paintArrow(Graphics2D g, int direction, Color color, int x, int y, int size) {
        Object[] hints = FlatUIUtils.setRenderingHints(g);
        g.setColor(color);
        FlatUIUtils.paintArrow(g, x, y, size, size, direction, false, ARROW_WIDTH, 1, 0, 0);
        FlatUIUtils.resetRenderingHints(g, hints);
    }

    private static void paintPicture(Graphics2D graphics, String name, Color color, int x, int y, int size) {
        int shown = art(name).getWidth() == SMALL && size < SMALL + SMALL / 4 ? SMALL : size;
        int left = x - (shown - size) / 2;
        int top = y - (shown - size) / 2;
        HiDPIUtils.paintAtScale1x(graphics, left, top, shown, shown,
                (g, atX, atY, width, height, scale) -> g.drawImage(READY.computeIfAbsent(
                        new Look(name, Math.max(1, Math.min(width, height)), color.getRGB()), GameIcons::drawn),
                        atX, atY, null));
    }

    private static BufferedImage drawn(Look look) {
        BufferedImage art = art(look.name());
        boolean exact = art.getWidth() == look.pixels();
        BufferedImage fitting = exact ? art : fitted(art.getWidth() == SMALL ? sharpened(art) : art, look.pixels());
        Color color = new Color(look.color(), true);
        BufferedImage drawn = new BufferedImage(look.pixels(), look.pixels(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < look.pixels(); y++) {
            for (int x = 0; x < look.pixels(); x++) {
                int pixel = fitting.getRGB(x, y);
                drawn.setRGB(x, y, (pixel >>> 24) * color.getAlpha() / 255 << 24
                        | shaded(color.getRed(), pixel >> 16 & 0xFF) << 16
                        | shaded(color.getGreen(), pixel >> 8 & 0xFF) << 8
                        | shaded(color.getBlue(), pixel & 0xFF));
            }
        }
        return drawn;
    }

    private static int shaded(int color, int light) {
        return (int) Math.round(color * (1 - SHADE * (255 - light) / 255));
    }

    private static BufferedImage fitted(BufferedImage art, int pixels) {
        BufferedImage fitting = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        double step = (double) art.getWidth() / pixels;
        for (int y = 0; y < pixels; y++) {
            for (int x = 0; x < pixels; x++) {
                fitting.setRGB(x, y, average(art, x * step, y * step, step));
            }
        }
        return fitting;
    }

    private static int average(BufferedImage art, double left, double top, double step) {
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        for (int y = (int) top; y < Math.min(art.getHeight(), Math.ceil(top + step)); y++) {
            double tall = Math.min(y + 1, top + step) - Math.max(y, top);
            for (int x = (int) left; x < Math.min(art.getWidth(), Math.ceil(left + step)); x++) {
                double share = tall * (Math.min(x + 1, left + step) - Math.max(x, left));
                int pixel = art.getRGB(x, y);
                double weight = share * (pixel >>> 24);
                alpha += weight;
                red += weight * (pixel >> 16 & 0xFF);
                green += weight * (pixel >> 8 & 0xFF);
                blue += weight * (pixel & 0xFF);
            }
        }
        if (alpha == 0) {
            return 0;
        }
        return (int) Math.round(alpha / (step * step)) << 24 | (int) Math.round(red / alpha) << 16
                | (int) Math.round(green / alpha) << 8 | (int) Math.round(blue / alpha);
    }

    private static BufferedImage sharpened(BufferedImage small) {
        int size = small.getWidth() * SHARPENED;
        BufferedImage large = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = large.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(small, 0, 0, size, size, null);
        g.dispose();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int pixel = large.getRGB(x, y);
                int alpha = Math.clamp(Math.round(((pixel >>> 24) - 127.5) * 3 + 127.5), 0, 255);
                large.setRGB(x, y, alpha << 24 | pixel & 0xFFFFFF);
            }
        }
        return large;
    }

    private static BufferedImage art(String name) {
        return ART.computeIfAbsent(NAMES.getProperty(name), GameIcons::read);
    }

    private static BufferedImage read(String file) {
        try (InputStream in = GameIcons.class.getResourceAsStream(FOLDER + file + ".png")) {
            BufferedImage picture = ImageIO.read(in);
            return picture.getWidth() == SMALL && picture.getHeight() == SMALL ? picture : trimmed(picture);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read the icon " + file, e);
        }
    }

    private static BufferedImage trimmed(BufferedImage picture) {
        int left = picture.getWidth();
        int top = picture.getHeight();
        int right = 0;
        int bottom = 0;
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = 0; x < picture.getWidth(); x++) {
                if (picture.getRGB(x, y) >>> 24 > FAINT) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x + 1);
                    bottom = Math.max(bottom, y + 1);
                }
            }
        }
        int size = Math.max(right - left, bottom - top);
        BufferedImage trimmed = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = trimmed.createGraphics();
        g.drawImage(picture, (size - right - left) / 2, (size - bottom - top) / 2, null);
        g.dispose();
        return trimmed;
    }

    private static Properties names() {
        Properties names = new Properties();
        try (InputStream in = GameIcons.class.getResourceAsStream(FOLDER + "icons.properties")) {
            names.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read the names of the icons", e);
        }
        return names;
    }

    private GameIcons() {
    }
}
