package com.evefarm.ui;

import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Place;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import com.evefarm.ui.StarMapOverlayView.Portraits;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.evefarm.ui.StarMapOverlaySettings.WHOLE;

final class StarMapOverlayWindow {

    private static final int GRIP = 14;
    private static final int LEAST_WIDTH = 200;
    private static final int LEAST_HEIGHT = 150;
    private static final int WHEEL_STEP = 6;

    private final StarMapOverlaySettings settings;
    private final StarMapOverlayView mapView;
    private final StarMapOverlayView textView;
    private final StarMapOverlaySheet map;
    private final StarMapOverlaySheet text;
    private final Supplier<List<Rectangle>> screens;
    private final JPanel bar = new Bar();
    private final Hand hand = new Hand();
    private StarMapOverlayScene scene = StarMapOverlayScene.saying(" ");
    private Runnable done = () -> {
    };
    private boolean moving;

    StarMapOverlayWindow(StarMapOverlaySettings settings, Portraits portraits) {
        this(settings, portraits, StarMapOverlaySheet::new, StarMapOverlayWindow::mainScreenAndAll);
    }

    StarMapOverlayWindow(StarMapOverlaySettings settings, Portraits portraits,
                         Function<StarMapOverlayView, StarMapOverlaySheet> sheets,
                         Supplier<List<Rectangle>> screens) {
        this.settings = settings;
        this.screens = screens;
        mapView = new StarMapOverlayView(settings, portraits);
        textView = new StarMapOverlayView(settings, portraits);
        map = sheets.apply(mapView);
        text = sheets.apply(textView);
        JButton doneButton = new JButton("Done");
        doneButton.setFocusable(false);
        doneButton.addActionListener(e -> done.run());
        bar.add(new JLabel("Drag the map or the text. Edges resize, the wheel zooms."), BorderLayout.CENTER);
        bar.add(doneButton, BorderLayout.EAST);
    }

    void onDone(Runnable action) {
        done = action;
    }

    static Rectangle area(Rectangle screen, StarMapOverlaySettings settings, Size size) {
        Dimension box = new Dimension(Math.max(LEAST_WIDTH, screen.width * settings.get(size, Dial.WIDTH) / WHOLE),
                Math.max(LEAST_HEIGHT, screen.height * settings.get(size, Dial.HEIGHT) / WHOLE));
        Point spot = settings.spot(size, Piece.MAP);
        return settings.place(size, Piece.MAP) == Place.OWN
                ? new Rectangle(screen.x + screen.width * spot.x / WHOLE - box.width / 2,
                screen.y + screen.height * spot.y / WHOLE - box.height / 2, box.width, box.height)
                : inside(screen, box, spot);
    }

    static Rectangle inside(Rectangle screen, Dimension box, Point spot) {
        return new Rectangle(screen.x + (screen.width - box.width) * spot.x / WHOLE,
                screen.y + (screen.height - box.height) * spot.y / WHOLE, box.width, box.height);
    }

    static void keep(Rectangle area, Rectangle screen, StarMapOverlaySettings settings, Size size) {
        settings.set(size, Dial.WIDTH, share(area.width, screen.width));
        settings.set(size, Dial.HEIGHT, share(area.height, screen.height));
        settings.place(size, Piece.MAP, middleOf(area, screen));
    }

    static Point middleOf(Rectangle area, Rectangle screen) {
        return new Point(share(area.x + area.width / 2 - screen.x, screen.width),
                share(area.y + area.height / 2 - screen.y, screen.height));
    }

    static Point spotOf(Rectangle area, Rectangle screen) {
        return new Point(share(area.x - screen.x, screen.width - area.width),
                share(area.y - screen.y, screen.height - area.height));
    }

    private static int share(int part, int whole) {
        return whole <= 0 ? WHOLE / 2 : Math.clamp(Math.round((double) WHOLE * part / whole), 0, WHOLE);
    }

    private static List<Rectangle> mainScreenAndAll() {
        GraphicsEnvironment here = GraphicsEnvironment.getLocalGraphicsEnvironment();
        return Stream.concat(Stream.of(here.getDefaultScreenDevice()), Stream.of(here.getScreenDevices()))
                .map(screen -> screen.getDefaultConfiguration().getBounds()).toList();
    }

    private Rectangle screen() {
        List<Rectangle> all = screens.get();
        int chosen = settings.get(Amount.SCREEN);
        return all.get(chosen < all.size() ? chosen : 0);
    }

    private void keepScreen(Point middle) {
        List<Rectangle> all = screens.get();
        if (!screen().contains(middle)) {
            IntStream.range(1, all.size()).filter(i -> all.get(i).contains(middle)).findFirst()
                    .ifPresent(i -> settings.set(Amount.SCREEN, i));
        }
    }

    boolean isShown() {
        return map.isShown();
    }

    Rectangle bounds() {
        return map.bounds();
    }

    Point spot(Piece piece) {
        Size size = settings.size();
        if (settings.place(size, piece) == Place.OWN) {
            return settings.spot(size, piece);
        }
        Rectangle screen = screen();
        Rectangle area = area(screen, settings, size);
        return piece == Piece.MAP ? middleOf(area, screen) : spotOf(textArea(area, screen), screen);
    }

    private Rectangle textArea(Rectangle mapArea, Rectangle screen) {
        Size size = settings.size();
        Rectangle box = new StarMapOverlayPainter(scene, settings, size,
                isTextWithMap() ? mapArea.width : screen.width, mapArea.height, mapView.getFont()).linesBox();
        if (!isTextWithMap()) {
            return inside(screen, box.getSize(), settings.spot(size, Piece.TEXT));
        }
        box.translate(mapArea.x, mapArea.y);
        return box;
    }

    private boolean isTextWithMap() {
        return settings.place(settings.size(), Piece.TEXT) == Place.WITH_MAP;
    }

    private static Rectangle keptIn(Rectangle screen, Rectangle box) {
        return new Rectangle(Math.max(screen.x, Math.min(box.x, screen.x + screen.width - box.width)),
                Math.max(screen.y, Math.min(box.y, screen.y + screen.height - box.height)), box.width, box.height);
    }

    boolean show(StarMapOverlayScene next) {
        scene = next;
        if (hand.isDragging()) {
            draw(true);
            return true;
        }
        return place();
    }

    private void draw(boolean textApart) {
        mapView.show(textApart ? scene.withoutLines() : scene);
        textView.show(scene.onlyLines());
    }

    private boolean place() {
        Rectangle screen = screen();
        Rectangle mapArea = area(screen, settings, settings.size());
        Rectangle textArea = textArea(mapArea, screen);
        boolean textApart = !scene.lines().isEmpty()
                && (moving || !isTextWithMap() || !screen.contains(textArea));
        draw(textApart);
        if (!map.show(mapArea, screen) || textApart && !text.show(keptIn(screen, textArea), screen)) {
            hide();
            return false;
        }
        if (!textApart) {
            text.hide();
        }
        Rectangle covered = text.isShown() ? new Rectangle(text.area()) : new Rectangle();
        covered.translate(-mapArea.x, -mapArea.y);
        mapView.keepBarOff(covered);
        return true;
    }

    void hide() {
        move(false);
        map.hide();
        text.hide();
    }

    void raise() {
        if (!moving) {
            map.raise();
            text.raise();
        }
    }

    void leaveFree(Window above) {
        mapView.leaveFree(above);
        textView.leaveFree(above);
    }

    void move(boolean on) {
        if (moving == on || on && !isShown()) {
            return;
        }
        moving = on;
        map.letClicksThrough(!on);
        text.letClicksThrough(!on);
        for (StarMapOverlayView view : List.of(mapView, textView)) {
            view.move(on);
            if (on) {
                view.addMouseListener(hand);
                view.addMouseMotionListener(hand);
                view.addMouseWheelListener(hand);
            } else {
                view.removeMouseListener(hand);
                view.removeMouseMotionListener(hand);
                view.removeMouseWheelListener(hand);
            }
        }
        if (on) {
            mapView.add(bar);
        } else {
            mapView.remove(bar);
        }
        mapView.revalidate();
        place();
    }

    private static final class Bar extends JPanel {

        Bar() {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 8));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            FlatUIUtils.setRenderingHints(g);
            StarMapCard.paintBox(g, StarMapColors.ofTheme(), new Rectangle(getSize()));
            g.dispose();
        }
    }

    private final class Hand extends MouseAdapter {

        private boolean onText;
        private Point from;
        private Rectangle before;
        private int across;
        private int down;

        boolean isDragging() {
            return from != null;
        }

        private int side(int at, int length) {
            return onText ? 0 : at < GRIP ? -1 : at >= length - GRIP ? 1 : 0;
        }

        private void feel(MouseEvent e) {
            onText = e.getComponent() == textView;
            across = side(e.getX(), mapView.getWidth());
            down = side(e.getY(), mapView.getHeight());
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            feel(e);
            int cursor = across == 0 && down == 0 ? Cursor.MOVE_CURSOR
                    : across == 0 ? down < 0 ? Cursor.N_RESIZE_CURSOR : Cursor.S_RESIZE_CURSOR
                    : down == 0 ? across < 0 ? Cursor.W_RESIZE_CURSOR : Cursor.E_RESIZE_CURSOR
                    : down < 0 ? across < 0 ? Cursor.NW_RESIZE_CURSOR : Cursor.NE_RESIZE_CURSOR
                    : across < 0 ? Cursor.SW_RESIZE_CURSOR : Cursor.SE_RESIZE_CURSOR;
            e.getComponent().setCursor(Cursor.getPredefinedCursor(cursor));
        }

        @Override
        public void mousePressed(MouseEvent e) {
            feel(e);
            from = e.getLocationOnScreen();
            before = onText ? text.area() : map.area();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (from == null) {
                return;
            }
            Point now = e.getLocationOnScreen();
            Rectangle area = dragged(before, now.x - from.x, now.y - from.y, across, down);
            if (onText) {
                text.place(area, area);
                return;
            }
            map.place(area, area);
            if (text.isShown()) {
                Rectangle beside = textArea(area, screen());
                text.place(beside, beside);
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (from == null) {
                return;
            }
            Rectangle area = onText ? text.area() : map.area();
            if (onText && !area.equals(before)) {
                settings.place(settings.size(), Piece.TEXT, spotOf(area, screen()));
            } else if (!area.equals(before)) {
                keepScreen(new Point((int) area.getCenterX(), (int) area.getCenterY()));
                keep(area, screen(), settings, settings.size());
            }
            from = null;
            place();
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent e) {
            Size size = settings.size();
            Dial dial = e.getComponent() == textView ? Dial.TEXT : Dial.ZOOM;
            settings.set(size, dial, settings.get(size, dial)
                    - (int) Math.round(WHEEL_STEP * e.getPreciseWheelRotation()));
        }
    }

    static Rectangle dragged(Rectangle before, int x, int y, int across, int down) {
        if (across == 0 && down == 0) {
            return new Rectangle(before.x + x, before.y + y, before.width, before.height);
        }
        int width = Math.max(LEAST_WIDTH, before.width + across * x);
        int height = Math.max(LEAST_HEIGHT, before.height + down * y);
        return new Rectangle(across < 0 ? before.x + before.width - width : before.x,
                down < 0 ? before.y + before.height - height : before.y, width, height);
    }
}
