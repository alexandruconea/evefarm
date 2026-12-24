package com.evefarm.ui;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.ui.StarMapOverlayScene.Line;
import com.evefarm.ui.StarMapOverlayScene.Words;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Size;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleBinaryOperator;
import java.util.stream.IntStream;

import static com.evefarm.ui.StarMapOverlaySettings.WHOLE;

final class StarMapOverlayPainter {

    static final int ME = 34;
    static final int OTHER = 24;
    static final int STEP = 17;
    private static final double OTHER_GAP = 4;
    private static final double CLOSE_UP = 52;
    private static final double SOFT = 0.32;
    private static final double STUB = 0.45;
    private static final double LONGEST_STUB = 0.6;
    private static final double GLOW = 24;
    private static final int EDGE = 8;
    private static final int PAD_ACROSS = 18;
    private static final int PAD_DOWN = 10;
    private static final int LINES_GAP = 12;
    private static final double NAME_REACH = 2.5;
    private static final double NAME_HEIGHT = 1.4;
    private static final double FEATHER = 8;
    private static final double UNDER_LINES = 0.25;
    private static final double SEEN = 0.25;
    private static final int LINE_GAP = 2;
    private static final int NAME_GAP = 2;
    private static final int CORNER = 12;
    private static final float HALO = 3.2f;
    private static final float TITLE_GROWTH = 1.5f;
    private static final double SMALLER = 0.96;
    private static final Color SHADE = new Color(4, 8, 12);
    private static final Color LINK = new Color(0xC4DFE6);
    private static final Color NOTHING_THERE = new Color(0x8A9BA3);
    private static final FontRenderContext UNSCALED = new FontRenderContext(null, true, false);

    private record End(int to, double x, double y) {
    }

    private final StarMapOverlayScene scene;
    private final StarMapOverlaySettings settings;
    private final StarMap map;
    private final Size size;
    private final int width;
    private final int height;
    private final Font font;
    private final Font bold;
    private final Font plain;
    private final Font title;
    private final double linesWidth;
    private final double linesHeight;
    private final double scale;
    private final double dot;
    private final boolean soft;
    private double centerX;
    private double centerY;
    private double linesTop;
    private final List<Rectangle2D> taken = new ArrayList<>();
    private final List<End> ends = new ArrayList<>();
    private final Map<Integer, Rectangle2D> namesAt = new HashMap<>();
    private final Map<Integer, Rectangle2D> endsAt = new HashMap<>();

    StarMapOverlayPainter(StarMapOverlayScene scene, StarMapOverlaySettings settings, Size size, int width,
                          int height, Font font) {
        this.scene = scene;
        this.settings = settings;
        this.size = size;
        this.width = width;
        this.height = height;
        map = scene.map();
        this.font = font.deriveFont(font.getSize2D() * settings.get(Amount.LETTERS) / 100);
        bold = this.font.deriveFont(Font.BOLD);
        plain = font.deriveFont(font.getSize2D() * settings.get(size, Dial.TEXT) / 100);
        title = plain.deriveFont(Font.BOLD, plain.getSize2D() * TITLE_GROWTH);
        linesWidth = scene.lines().stream().mapToDouble(this::width).max().orElse(0);
        linesHeight = scene.lines().stream().mapToDouble(this::height).sum();
        scale = scale(settings, size);
        dot = Math.clamp(scale * 0.1, 3, 6.5) * settings.get(Amount.DOTS) / 100;
        soft = settings.shows(Part.SOFT_EDGES);
        centerX = map == null ? 0 : scene.places().get(scene.here()).getX();
        centerY = map == null ? 0 : scene.places().get(scene.here()).getY();
        linesTop = map == null ? (height - linesHeight) / 2 : closestFreePlaceAbove();
    }

    StarMapOverlayPainter gliding(double awayX, double awayY, double linesTop) {
        centerX += awayX;
        centerY += awayY;
        this.linesTop = linesTop;
        return this;
    }

    Map<Integer, Rectangle2D> namesAt() {
        return namesAt;
    }

    Map<Integer, Rectangle2D> endsAt() {
        return endsAt;
    }

    static double scale(StarMapOverlaySettings settings, Size size) {
        return CLOSE_UP * settings.get(size, Dial.ZOOM) / 100;
    }

    private Font font(Line line) {
        return line.title() ? title : plain;
    }

    private double height(Line line) {
        return Math.ceil(font(line).getSize2D() * 1.2) + LINE_GAP;
    }

    private double width(Line line) {
        return line.words().stream()
                .mapToDouble(words -> font(line).getStringBounds(words.text(), UNSCALED).getWidth()).sum();
    }

    private double room() {
        return width - 2.0 * (map == null ? PAD_ACROSS : EDGE);
    }

    private double closestFreePlaceAbove() {
        double across = Math.min(room(), linesWidth);
        double top = middle() - ME / 2.0 - LINES_GAP - linesHeight;
        for (Rectangle2D system : scene.places().keySet().stream().filter(this::isSeen).map(this::roomOf)
                .sorted(Comparator.comparingDouble(Rectangle2D::getY).reversed()).toList()) {
            if (system.intersects((width - across) / 2, top, across, linesHeight)) {
                top = system.getY() - LINES_GAP - linesHeight;
            }
        }
        return Math.max(EDGE, top);
    }

    private boolean isSeen(int system) {
        return strength(x(system), y(system)) > SEEN;
    }

    private Rectangle2D roomOf(int system) {
        double radius = radius(system);
        boolean crewed = system != scene.here() && scene.crew().others().containsKey(system);
        double above = Math.max(radius + (crewed ? OTHER_GAP + OTHER : 0),
                scene.lost().containsKey(system) ? GLOW : 0);
        double name = isNamed(system) ? font.getSize2D() : 0;
        double beside = Math.max(radius, NAME_REACH * name);
        return new Rectangle2D.Double(x(system) - beside, y(system) - above, 2 * beside,
                above + radius + NAME_HEIGHT * name);
    }

    double linesTop() {
        return linesTop;
    }

    Rectangle2D linesArea() {
        double across = Math.min(room(), linesWidth);
        return new Rectangle2D.Double((width - across) / 2, linesTop, across, linesHeight);
    }

    Rectangle linesBox() {
        int across = Math.min(width, (int) Math.ceil(linesWidth) + 2 * PAD_ACROSS);
        return new Rectangle((width - across) / 2, (int) Math.round(linesTop) - PAD_DOWN, across,
                (int) Math.ceil(linesHeight) + 2 * PAD_DOWN);
    }

    double middle() {
        return height / 2.0;
    }

    double x(int system) {
        return width / 2.0 + (scene.places().get(system).getX() - centerX) * scale;
    }

    double y(int system) {
        return middle() + (scene.places().get(system).getY() - centerY) * scale;
    }

    double radius(int system) {
        double weight = scene.look().weight(system);
        return dot * (weight == 0 ? 0.75 : 0.8 + 0.5 * weight);
    }

    Point2D firstPortrait(int system, int pilots) {
        return system == scene.here() ? new Point2D.Double(width / 2.0 + (ME + OTHER) / 2.0, middle())
                : new Point2D.Double(x(system) - STEP * (pilots - 1) / 2.0,
                y(system) - radius(system) - OTHER_GAP - OTHER / 2.0);
    }

    double strength(double x, double y) {
        if (!soft) {
            return x < 0 || y < 0 || x > width || y > height ? 0 : 1;
        }
        double across = 2 * x / width - 1;
        double down = 2 * y / height - 1;
        double out = Math.sqrt(Math.sqrt(across * across * across * across + down * down * down * down));
        double share = Math.clamp((1 - out) / SOFT, 0, 1);
        return share * share * (3 - 2 * share);
    }

    void paint(BufferedImage image, double pixels) {
        Graphics2D g = image.createGraphics();
        g.scale(pixels, pixels);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Rectangle2D whole = new Rectangle2D.Double(0, 0, width, height);
        Shape box = Shapes.box(0.5, 0.5, width - 1.0, height - 1.0, CORNER);
        if (map != null) {
            Shape everything = g.getClip();
            g.clip(box);
            paintMap(g);
            g.setClip(everything);
            if (!scene.lines().isEmpty()) {
                Rectangle2D lines = linesArea();
                fade(image, pixels, around(lines, FEATHER),
                        (x, y) -> Math.clamp(away(lines, x, y) / FEATHER, UNDER_LINES, 1));
            }
        }
        g.setComposite(AlphaComposite.DstOver);
        g.setColor(UiColors.withAlpha(SHADE, 255 * settings.get(size, Dial.DARKNESS) / 100));
        g.fill(soft ? whole : box);
        g.setComposite(AlphaComposite.SrcOver);
        if (soft) {
            fade(image, pixels, whole, this::strength);
        }
        if (scene.message() == null) {
            paintLines(g);
        } else {
            paintMessage(g);
        }
        if (settings.shows(Part.FRAME)) {
            g.setColor(UiColors.withAlpha(StarMapOverlayScene.ACCENT, 130));
            g.setStroke(new BasicStroke(1));
            g.draw(box);
        }
        g.dispose();
    }

    private static void fade(BufferedImage image, double pixels, Rectangle2D area, DoubleBinaryOperator strength) {
        int[] colors = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Rectangle part = new Rectangle2D.Double(area.getX() * pixels, area.getY() * pixels, area.getWidth() * pixels,
                area.getHeight() * pixels).getBounds().intersection(image.getRaster().getBounds());
        IntStream.range(part.y, part.y + part.height).parallel().forEach(row -> {
            int start = row * image.getWidth() + part.x;
            for (int i = start; i < start + part.width; i++) {
                int color = colors[i];
                if (color != 0) {
                    int share = (int) Math.round(256 * strength.applyAsDouble((part.x + i - start + 0.5) / pixels,
                            (row + 0.5) / pixels));
                    if (share < 256) {
                        colors[i] = ((color >>> 8 & 0xFF00FF) * share & 0xFF00FF00)
                                | ((color & 0xFF00FF) * share >>> 8 & 0xFF00FF);
                    }
                }
            }
        });
    }

    private static Rectangle2D around(Rectangle2D area, double room) {
        return new Rectangle2D.Double(area.getX() - room, area.getY() - room, area.getWidth() + 2 * room,
                area.getHeight() + 2 * room);
    }

    private static double away(Rectangle2D area, double x, double y) {
        return Math.hypot(Math.max(0, Math.abs(x - area.getCenterX()) - area.getWidth() / 2),
                Math.max(0, Math.abs(y - area.getCenterY()) - area.getHeight() / 2));
    }

    private boolean isUnderLines(int system) {
        return !scene.lines().isEmpty() && around(linesArea(), radius(system)).contains(x(system), y(system));
    }

    double strength(int system) {
        return !scene.places().containsKey(system) || isUnderLines(system) ? 0 : strength(x(system), y(system));
    }

    private boolean isNear(int system) {
        double margin = GLOW + ME;
        return x(system) > -margin && y(system) > -margin && x(system) < width + margin
                && y(system) < height + margin;
    }

    private void paintMap(Graphics2D g) {
        List<Integer> systems = scene.places().keySet().stream().filter(this::isNear)
                .filter(system -> !isUnderLines(system)).toList();
        paintLinks(g);
        paintWay(g);
        systems.forEach(system -> paintSystem(g, system));
        placeNames(g, systems);
    }

    private void paintLinks(Graphics2D g) {
        List<Line2D> inside = new ArrayList<>();
        List<Line2D> between = new ArrayList<>();
        ends.clear();
        for (int from : scene.places().keySet()) {
            for (int to : map.neighbors(from)) {
                if (!isWhole(from, to)) {
                    if (isNear(from)) {
                        paintStub(g, from, to);
                    }
                } else if (from < to && !isOnWay(from, to) && (isNear(from) || isNear(to))) {
                    (isDashed(from, to) ? between : inside).add(line(from, to));
                }
            }
        }
        paintLines(g, inside, stroke(1.4f, false));
        paintLines(g, between, stroke(1.4f, true));
    }

    private boolean isWhole(int from, int to) {
        Point2D start = scene.places().get(from);
        Point2D end = scene.places().get(to);
        return start != null && end != null && start.distance(end) <= StarMapCloseUp.LONGEST;
    }

    private boolean isDashed(int from, int to) {
        return region(from) != region(to) || scene.closeUp().isLong(from, to);
    }

    private static BasicStroke stroke(float thick, boolean dashed) {
        return dashed ? new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {5, 4}, 0)
                : new BasicStroke(thick);
    }

    private static void paintLines(Graphics2D g, List<Line2D> lines, BasicStroke stroke) {
        g.setStroke(new BasicStroke(HALO));
        g.setColor(UiColors.withAlpha(Color.BLACK, 80));
        lines.forEach(g::draw);
        g.setStroke(stroke);
        g.setColor(UiColors.withAlpha(LINK, 165));
        lines.forEach(g::draw);
    }

    private void paintStub(Graphics2D g, int from, int to) {
        Point2D there = scene.places().get(to);
        Point2D step = there == null ? scene.closeUp().step(from, to)
                : new Point2D.Double((x(to) - x(from)) / scale, (y(to) - y(from)) / scale);
        double share = Math.min(STUB, LONGEST_STUB / step.distance(0, 0)) * scale;
        double endX = x(from) + step.getX() * share;
        double endY = y(from) + step.getY() * share;
        boolean next = isOnWay(from, to);
        Color color = next ? StarMapOverlayScene.ACCENT : LINK;
        g.setStroke(stroke(next ? 3 : 1.4f, isDashed(from, to)));
        g.setPaint(new GradientPaint((float) x(from), (float) y(from), UiColors.withAlpha(color, next ? 255 : 150),
                (float) endX, (float) endY, UiColors.withAlpha(color, 0)));
        g.draw(new Line2D.Double(x(from), y(from), endX, endY));
        if (scene.jumps().containsKey(to)) {
            ends.add(new End(to, endX, endY));
        }
    }

    private long region(int system) {
        return map.system(system).regionId();
    }

    private Line2D line(int from, int to) {
        return new Line2D.Double(x(from), y(from), x(to), y(to));
    }

    private boolean isOnWay(int from, int to) {
        int start = scene.way().indexOf(from);
        int end = scene.way().indexOf(to);
        return start >= 0 && end >= 0 && Math.abs(start - end) == 1;
    }

    private void paintWay(Graphics2D g) {
        Path2D way = new Path2D.Double();
        int last = -1;
        for (int system : scene.way()) {
            if (isWhole(last, system)) {
                way.lineTo(x(system), y(system));
            } else if (scene.places().containsKey(system)) {
                way.moveTo(x(system), y(system));
            }
            last = system;
        }
        g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UiColors.withAlpha(StarMapOverlayScene.ACCENT, 80));
        g.draw(way);
        g.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(StarMapOverlayScene.ACCENT);
        g.draw(way);
    }

    private void paintSystem(Graphics2D g, int system) {
        double x = x(system);
        double y = y(system);
        double radius = radius(system);
        if (scene.lost().containsKey(system)) {
            g.setPaint(new RadialGradientPaint((float) x, (float) y, (float) GLOW, new float[] {0.15f, 1},
                    new Color[] {UiColors.withAlpha(StarMapOverlayScene.DANGER, 175),
                            UiColors.withAlpha(StarMapOverlayScene.DANGER, 0)}));
            g.fill(new Ellipse2D.Double(x - GLOW, y - GLOW, 2 * GLOW, 2 * GLOW));
        }
        g.setColor(UiColors.withAlpha(Color.BLACK, 170));
        g.fill(mark(system, radius + 1.8));
        g.setColor(scene.look().weight(system) == 0 ? NOTHING_THERE : scene.look().fill(system));
        g.fill(mark(system, radius));
        if (scene.avoided().contains(system)) {
            double arm = radius + 2;
            g.setColor(StarMapOverlayScene.DANGER);
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(x - arm, y - arm, x + arm, y + arm));
            g.draw(new Line2D.Double(x - arm, y + arm, x + arm, y - arm));
        }
    }

    private Shape mark(int system, double radius) {
        boolean square = settings.shows(Part.STATIONS) && !map.stationsIn(map.system(system).id()).isEmpty();
        double x = x(system);
        double y = y(system);
        return square ? new Rectangle2D.Double(x - radius, y - radius, 2 * radius, 2 * radius)
                : new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    private void placeNames(Graphics2D g, List<Integer> systems) {
        taken.clear();
        taken.add(linesArea());
        int here = scene.here();
        taken.add(new Rectangle2D.Double((width - ME) / 2.0, middle() - ME / 2.0, ME, ME));
        for (int system : systems) {
            double radius = radius(system) + 1;
            if (system != here) {
                taken.add(new Rectangle2D.Double(x(system) - radius, y(system) - radius, 2 * radius, 2 * radius));
            }
        }
        scene.crew().others().forEach((system, others) -> {
            if (systems.contains(system)) {
                Point2D first = firstPortrait(system, others.size());
                taken.add(new Rectangle2D.Double(first.getX() - OTHER / 2.0, first.getY() - OTHER / 2.0,
                        OTHER + STEP * (others.size() - 1), OTHER));
            }
        });
        scene.lost().forEach((system, ships) -> {
            if (system != here && systems.contains(system)) {
                placeLost(g, system, ships);
            }
        });
        Set<Integer> important = new HashSet<>(scene.way());
        important.add(here);
        placeName(g, here, true);
        systems.stream().filter(system -> system != here && important.contains(system))
                .forEach(system -> placeName(g, system, true));
        systems.stream().filter(system -> !important.contains(system)).forEach(system -> placeName(g, system, false));
        for (End end : ends) {
            Rectangle2D area = placeName(g, end.to(), "to ", end.x(), end.y(), 1, important.contains(end.to()),
                    StarMapOverlayScene.QUIET);
            if (area != null) {
                endsAt.put(end.to(), area);
            }
        }
    }

    private void placeLost(Graphics2D g, int system, int ships) {
        String text = String.valueOf(ships);
        FontMetrics metrics = g.getFontMetrics(bold);
        double left = x(system) + radius(system) + 4;
        double above = y(system) - radius(system) - 2 - metrics.getAscent() * 0.6;
        taken.add(new Rectangle2D.Double(left, above, metrics.stringWidth(text), metrics.getAscent()));
        write(g, text, bold, StarMapOverlayScene.DANGER, left, above + metrics.getAscent());
    }

    private boolean isNamed(int system) {
        return switch (settings.names()) {
            case ALL -> true;
            case NEAR -> scene.jumps().get(system) <= 1 || scene.way().contains(system);
            case NONE -> false;
        };
    }

    private void placeName(Graphics2D g, int system, boolean important) {
        Rectangle2D area = placeName(g, system, "", x(system), y(system),
                system == scene.here() ? ME / 2.0 + 3 : radius(system) + 2, important,
                important ? StarMapOverlayScene.INK : UiColors.withAlpha(StarMapOverlayScene.INK, 210));
        if (area != null) {
            namesAt.put(system, area);
        }
    }

    private Rectangle2D placeName(Graphics2D g, int system, String before, double x, double y, double away,
                                  boolean important, Color ink) {
        if (!isNamed(system)) {
            return null;
        }
        Font used = important ? bold : font;
        FontMetrics metrics = g.getFontMetrics(used);
        FontMetrics small = g.getFontMetrics(font);
        String name = before + map.system(system).name();
        String note = note(system);
        double line = metrics.getAscent() + metrics.getDescent();
        double nameWidth = metrics.stringWidth(name);
        double noteWidth = note == null ? 0 : small.stringWidth(note);
        double wide = Math.max(nameWidth, noteWidth);
        double high = note == null ? line : 2 * line - 2;
        double[][] places = {{x - wide / 2, y + away}, {x - wide / 2, y - away - high},
                {x + away + 3, y - high / 2}, {x - away - 3 - wide, y - high / 2}};
        for (double[] place : places) {
            Rectangle2D area = new Rectangle2D.Double(place[0] - NAME_GAP, place[1], wide + 2 * NAME_GAP, high);
            if (taken.stream().noneMatch(area::intersects)) {
                taken.add(area);
                double shift = place[0] == places[2][0] ? 0 : place[0] == places[3][0] ? 1 : 0.5;
                write(g, name, used, ink, place[0] + (wide - nameWidth) * shift, place[1] + metrics.getAscent());
                if (note != null) {
                    write(g, note, font, UiColors.withAlpha(StarMapOverlayScene.QUIET, 220),
                            place[0] + (wide - noteWidth) * shift, place[1] + line - 2 + small.getAscent());
                }
                return area;
            }
        }
        return null;
    }

    private String note(int system) {
        if (settings.shows(Part.NEXT_REGIONS) && isDoorToAnotherRegion(system)) {
            return map.system(system).region();
        }
        return switch (settings.notes()) {
            case NOTHING -> null;
            case NUMBERS -> scene.look().value(system);
            case JUMPS -> system == scene.here() ? null : String.valueOf(scene.jumps().get(system));
        };
    }

    private boolean isDoorToAnotherRegion(int system) {
        StarSystem shown = map.system(system);
        int away = scene.jumps().get(system);
        return shown.regionId() != region(scene.here()) && IntStream.of(map.neighbors(system))
                .anyMatch(near -> scene.jumps().getOrDefault(near, away) < away && region(near) != shown.regionId());
    }

    private void paintLines(Graphics2D g) {
        double y = linesTop;
        for (Line line : scene.lines()) {
            double high = height(line);
            paintLine(g, line, y, high);
            y += high;
        }
    }

    private void paintLine(Graphics2D g, Line line, double y, double high) {
        Font fitting = fitting(g, line);
        FontMetrics metrics = g.getFontMetrics(fitting);
        double x = (width - room()) / 2 + (room() - width(line, metrics)) * leaning();
        for (Words words : line.words()) {
            write(g, words.text(), fitting, words.color(), x,
                    y + (high - metrics.getAscent() - metrics.getDescent()) / 2 + metrics.getAscent());
            x += metrics.stringWidth(words.text());
        }
    }

    private Font fitting(Graphics2D g, Line line) {
        Font fitting = font(line);
        double wide = width(line, g.getFontMetrics(fitting));
        while (wide > room() && fitting.getSize2D() > 1) {
            fitting = fitting.deriveFont((float) (fitting.getSize2D() * Math.min(SMALLER, room() / wide)));
            wide = width(line, g.getFontMetrics(fitting));
        }
        return fitting;
    }

    private static double width(Line line, FontMetrics metrics) {
        return line.words().stream().mapToDouble(words -> metrics.stringWidth(words.text())).sum();
    }

    private double leaning() {
        int across = map == null ? settings.spot(size, Piece.TEXT).x : WHOLE / 2;
        return across < WHOLE / 3 ? 0 : across > 2 * WHOLE / 3 ? 1 : 0.5;
    }

    private void paintMessage(Graphics2D g) {
        FontMetrics metrics = g.getFontMetrics(font);
        List<String> rows = wrap(scene.message(), metrics, (int) (width * 0.7));
        double y = height / 2.0 - rows.size() * metrics.getHeight() / 2.0 + metrics.getAscent();
        for (String row : rows) {
            write(g, row, font, StarMapOverlayScene.INK, (width - metrics.stringWidth(row)) / 2.0, y);
            y += metrics.getHeight();
        }
    }

    static List<String> wrap(String text, FontMetrics metrics, int most) {
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!row.isEmpty() && metrics.stringWidth(row + " " + word) > most) {
                rows.add(row.toString());
                row.setLength(0);
            }
            row.append(row.isEmpty() ? "" : " ").append(word);
        }
        rows.add(row.toString());
        return rows;
    }

    private static void write(Graphics2D g, String text, Font font, Color color, double x, double y) {
        float left = Math.round(x);
        float base = Math.round(y);
        g.setFont(font);
        g.setStroke(new BasicStroke(HALO, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UiColors.withAlpha(Color.BLACK, 185 * color.getAlpha() / 255));
        g.draw(font.createGlyphVector(g.getFontRenderContext(), text).getOutline(left, base));
        g.setColor(color);
        g.drawString(text, left, base);
    }
}
