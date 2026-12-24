package com.evefarm.ui;

import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

class StarMapOverlayView extends JComponent {

    interface Portraits {

        Icon of(long character, int size);
    }

    private record Away(double x, double y, double text) {

        private static final Away NOT = new Away(0, 0, 0);

        private Away times(double share) {
            return new Away(x * share, y * share, text * share);
        }
    }

    private static final int GLIDE_MILLIS = 600;
    private static final int FRAME_MILLIS = 12;
    private static final int EDGE = 8;
    private static final int RIM = 3;
    private static final Color GRAB = new Color(4, 8, 12, 110);

    private final StarMapOverlaySettings settings;
    private final Portraits portraits;
    private final Timer glide = new Timer(FRAME_MILLIS, e -> step());
    private StarMapOverlayScene scene = StarMapOverlayScene.saying(" ");
    private StarMapOverlayScene shown = scene;
    private StarMapOverlayPainter painter;
    private BufferedImage picture;
    private boolean stale = true;
    private boolean moving;
    private Window above;
    private Rectangle covered = new Rectangle();
    private StarMapOverlayScene behind;
    private double rest;
    private long left;
    private Away from = Away.NOT;
    private Away away = Away.NOT;

    StarMapOverlayView(StarMapOverlaySettings settings, Portraits portraits) {
        this.settings = settings;
        this.portraits = portraits;
        setOpaque(false);
        setFont(UIManager.getFont("Label.font"));
        settings.onChange(this::refresh);
    }

    void show(StarMapOverlayScene next) {
        if (next.equals(scene)) {
            return;
        }
        StarMapOverlayScene before = scene;
        scene = next;
        if (before.here() != next.here() || before.map() != next.map()) {
            startGliding(before);
        }
        showOnTheWay();
    }

    private void showOnTheWay() {
        shown = glide.isRunning() ? scene.arrivingFrom(behind, rest) : scene;
        refresh();
    }

    private StarMapOverlayPainter painter(StarMapOverlayScene drawn) {
        return new StarMapOverlayPainter(drawn, settings, settings.size(), getWidth(), getHeight(), getFont());
    }

    private void startGliding(StarMapOverlayScene before) {
        glide.stop();
        Away was = away;
        away = Away.NOT;
        if (!isShowing() || before.map() == null || before.map() != scene.map()) {
            return;
        }
        Point2D wayBack = scene.wayBack(before);
        from = new Away(wayBack.getX() + was.x(), wayBack.getY() + was.y(),
                painter(before).linesTop() + was.text() - painter(scene).linesTop());
        double pixels = Math.hypot(from.x(), from.y()) * StarMapOverlayPainter.scale(settings, settings.size());
        if (pixels < Math.hypot(getWidth(), getHeight())) {
            behind = before;
            rest = 1;
            away = from;
            left = System.nanoTime();
            glide.start();
        }
    }

    private void step() {
        double done = Math.min(1, (System.nanoTime() - left) / 1e6 / GLIDE_MILLIS);
        rest = 1 - done * done * (3 - 2 * done);
        away = from.times(rest);
        if (done >= 1) {
            glide.stop();
        }
        showOnTheWay();
    }

    boolean isGliding() {
        return glide.isRunning();
    }

    private void refresh() {
        stale = true;
        repaint();
    }

    void move(boolean on) {
        moving = on;
        repaint();
    }

    void leaveFree(Window window) {
        above = window;
        repaint();
    }

    void keepBarOff(Rectangle area) {
        covered = area;
        doLayout();
    }

    @Override
    public void doLayout() {
        Rectangle seen = getVisibleRect();
        for (Component bar : getComponents()) {
            Dimension wanted = bar.getPreferredSize();
            int width = Math.min(wanted.width, seen.width - 2 * EDGE);
            Rectangle place = new Rectangle(seen.x + (seen.width - width) / 2,
                    seen.y + seen.height - wanted.height - 2 * EDGE, width, wanted.height);
            if (place.intersects(covered)) {
                place.y = seen.y + 2 * EDGE;
            }
            bar.setBounds(place);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        if (above != null && above.isShowing()) {
            Rectangle under = above.getBounds();
            under.translate(-getLocationOnScreen().x, -getLocationOnScreen().y);
            Area free = new Area(new Rectangle(getSize()));
            free.subtract(new Area(under));
            g.clip(free);
        }
        if (moving) {
            g.setColor(GRAB);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(StarMapOverlayScene.ACCENT);
            g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
        }
        double pixels = Math.max(0.1, g.getTransform().getScaleX());
        draw(pixels);
        if (picture != null) {
            put(g, picture, 0, 0, 1);
            if (scene.map() != null) {
                putPilots(g, pixels);
            }
        }
        g.dispose();
    }

    private void put(Graphics2D g, BufferedImage image, double x, double y, double strength) {
        AffineTransform transform = g.getTransform();
        g.setComposite(AlphaComposite.SrcOver.derive(
                (float) (strength * settings.get(settings.size(), Dial.OPACITY) / 100)));
        g.setTransform(AffineTransform.getTranslateInstance(
                Math.round(transform.getTranslateX() + x * transform.getScaleX()),
                Math.round(transform.getTranslateY() + y * transform.getScaleY())));
        g.drawImage(image, 0, 0, null);
        g.setTransform(transform);
    }

    private void draw(double pixels) {
        int width = (int) Math.ceil(getWidth() * pixels);
        int height = (int) Math.ceil(getHeight() * pixels);
        if (width <= 0 || height <= 0) {
            return;
        }
        boolean fits = picture != null && picture.getWidth() == width && picture.getHeight() == height;
        if (!fits || stale) {
            picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            painter = painter(shown).gliding(away.x(), away.y(), painter(scene).linesTop() + away.text());
            painter.paint(picture, pixels);
            stale = false;
        }
    }

    private void putPilots(Graphics2D g, double pixels) {
        shown.crew().others().forEach((system, pilots) -> {
            double strength = painter.strength(system);
            if (strength > 0) {
                Point2D first = painter.firstPortrait(system, pilots.size());
                for (int i = 0; i < pilots.size(); i++) {
                    putPilot(g, pixels, pilots.get(i), first.getX() + i * StarMapOverlayPainter.STEP, first.getY(),
                            StarMapOverlayPainter.OTHER, StarMapOverlayScene.ACCENT, strength);
                }
            }
        });
        putPilot(g, pixels, shown.crew().me(), getWidth() / 2.0, painter.middle(), StarMapOverlayPainter.ME,
                StarMapOverlayScene.INK, 1);
    }

    private void putPilot(Graphics2D g, double pixels, long pilot, double x, double y, int size, Color ring,
                          double strength) {
        int side = (int) Math.ceil((size + 2 * RIM) * pixels);
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D face = image.createGraphics();
        FlatUIUtils.setRenderingHints(face);
        face.scale(pixels, pixels);
        face.translate(RIM, RIM);
        Ellipse2D circle = new Ellipse2D.Double(0, 0, size, size);
        face.setColor(StarMapOverlayScene.COLORS.card());
        face.fill(circle);
        if (pilot != 0) {
            face.setClip(circle);
            portraits.of(pilot, size).paintIcon(this, face, 0, 0);
            face.setClip(null);
        }
        face.setColor(UiColors.withAlpha(Color.BLACK, 130));
        face.setStroke(new BasicStroke(5));
        face.draw(circle);
        face.setColor(ring);
        face.setStroke(new BasicStroke(2.4f));
        face.draw(circle);
        face.dispose();
        put(g, image, x - size / 2.0 - RIM, y - size / 2.0 - RIM, strength);
    }
}
