package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.service.JumpPlanner.Way;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class StarMapPainter {

    static final int PORTRAIT_GAP = 6;
    static final int SELECTED_RING = 4;
    static final int STOP_RING = 3;
    static final double ARCH = 0.18;
    private static final double ARROWS_FROM = 45;
    private static final double ARROW = 5;
    private static final double NAMES_FROM = 30;
    private static final double NOTES_FROM = 5.5;
    private static final double HUBS_FROM = 5;
    private static final double TINY_UNTIL = 9;
    private static final double TERRITORY = 1.3;
    private static final double SAME_AREA = 2.2;
    private static final double EDGE = 8;
    private static final double HOLE_RING = 3;
    private static final double SMALLEST_HOLE_RING = 5;
    private static final double GLOWS_FROM = 0.55;
    private static final int BANDS = 8;
    private static final Set<Long> TRADE_HUBS = Set.of(30_000_142L, 30_002_187L, 30_002_659L, 30_002_510L,
            30_002_053L);

    record Scene(StarMap map, StarMapLook look, List<Integer> route, List<Integer> jumps, List<Integer> stops,
                 List<Way> others, Way pointed, Set<Integer> avoided, Shortcuts shortcuts, BitSet inRange,
                 int selected, int hovered, Set<Integer> marked, List<Rectangle> reserved) {
    }

    record Text(String text, Font font, Color color, Rectangle2D area, double baseline, boolean pinned) {

        Rectangle2D room() {
            return pinned ? new Rectangle2D.Double(area.getX() - EDGE, area.getY() - 2, area.getWidth() + 2 * EDGE,
                    area.getHeight() + 4) : area;
        }
    }

    private final Scene scene;
    private final StarMap map;
    private final StarMapLook look;
    private final StarMapColors colors;
    private final double scale;
    private final double width;
    private final double height;
    private final double[] xs;
    private final double[] ys;
    private final int[] visible;
    private final Set<Integer> endsOfHoles;
    private final List<Rectangle2D> reserved = new ArrayList<>();
    private final List<Text> texts = new ArrayList<>();

    StarMapPainter(Scene scene, StarMapCamera camera, Component component) {
        this.scene = scene;
        map = scene.map();
        look = scene.look();
        colors = look.colors();
        scale = camera.scale();
        width = component.getWidth();
        height = component.getHeight();
        xs = new double[map.size()];
        ys = new double[map.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = camera.screenX(map.x(i));
            ys[i] = camera.screenY(map.y(i));
        }
        double margin = Math.max(40, scale);
        visible = IntStream.range(0, xs.length).filter(i -> xs[i] > -margin && ys[i] > -margin
                && xs[i] < width + margin && ys[i] < height + margin).toArray();
        endsOfHoles = endsOfHoles(map, scene.route());
        reserved.addAll(scene.reserved());
        scene.marked().forEach(i -> reserved.add(new Rectangle2D.Double(xs[i] - StarMapView.PORTRAIT / 2.0,
                ys[i] - radius(i) - StarMapView.PORTRAIT - PORTRAIT_GAP, StarMapView.PORTRAIT,
                StarMapView.PORTRAIT)));
        placeRegionNames(component);
        placeSystemNames(component);
    }

    static double radius(StarMapLook look, double scale, int system) {
        double base = Math.clamp(scale * 0.15, 1.1, 7);
        double weight = look.weight(system);
        return weight == 0 ? base * 0.7 : base * (0.85 + 0.9 * weight);
    }

    private double radius(int system) {
        return radius(look, scale, system);
    }

    List<Text> texts() {
        return texts;
    }

    void paint(BufferedImage image, double pixels) {
        PictureBands.paint(image, BANDS, (g, top, bottom) -> {
            g.scale(pixels, pixels);
            paint(g, top / pixels, bottom / pixels);
        });
    }

    private void paint(Graphics2D g, double top, double bottom) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(colors.background());
        g.fill(new Rectangle2D.Double(0, top, width + 1, bottom - top + 1));
        double margin = Math.max(20, scale);
        int[] systems = IntStream.of(visible).filter(i -> ys[i] > top - margin && ys[i] < bottom + margin).toArray();
        paintTerritories(g, systems);
        paintLinks(g, top, bottom);
        paintHoveredLinks(g);
        paintShortcuts(g);
        paintOthers(g);
        paintRoute(g);
        paintJumps(g);
        paintRange(g, systems);
        paintSystems(g, systems);
        paintWormholes(g);
        paintStops(g);
        paintAvoided(g);
        texts.stream().filter(text -> text.area().getMaxY() > top - 4 && text.area().getMinY() < bottom + 4)
                .forEach(text -> paint(g, text));
    }

    private boolean inRange(int system) {
        return scene.inRange() != null && scene.inRange().get(system);
    }

    private void paintTerritories(Graphics2D g, int[] systems) {
        Map<Color, Path2D> areas = new LinkedHashMap<>();
        for (int i : systems) {
            Color territory = look.territory(i);
            if (territory == null) {
                continue;
            }
            Path2D area = areas.computeIfAbsent(territory, color -> new Path2D.Double());
            boolean alone = true;
            for (int neighbor : map.neighbors(i)) {
                if (territory.equals(look.territory(neighbor))
                        && Math.hypot(xs[i] - xs[neighbor], ys[i] - ys[neighbor]) < SAME_AREA * scale) {
                    alone = false;
                    area.moveTo(xs[i], ys[i]);
                    area.lineTo((xs[i] + xs[neighbor]) / 2, (ys[i] + ys[neighbor]) / 2);
                }
            }
            if (alone) {
                area.moveTo(xs[i], ys[i]);
                area.lineTo(xs[i], ys[i]);
            }
        }
        boolean tiny = scale < TINY_UNTIL;
        g.setStroke(new BasicStroke((float) (TERRITORY * scale),
                tiny ? BasicStroke.CAP_SQUARE : BasicStroke.CAP_ROUND, BasicStroke.JOIN_BEVEL));
        areas.forEach((color, area) -> {
            g.setColor(color);
            g.draw(area);
        });
    }

    private void paintLinks(Graphics2D g, double top, double bottom) {
        Path2D inside = new Path2D.Double();
        Path2D between = new Path2D.Double();
        Path2D far = new Path2D.Double();
        for (StarMap.Link link : map.links()) {
            double x1 = xs[link.from()];
            double y1 = ys[link.from()];
            double x2 = xs[link.to()];
            double y2 = ys[link.to()];
            if (Math.max(x1, x2) > 0 && Math.min(x1, x2) < width && Math.max(y1, y2) > top - 2
                    && Math.min(y1, y2) < bottom + 2) {
                Path2D path = link.sameConstellation() ? inside : link.sameRegion() ? between : far;
                path.moveTo(x1, y1);
                path.lineTo(x2, y2);
            }
        }
        double strength = Math.clamp((scale - 2) / 20, 0, 1);
        g.setStroke(new BasicStroke((float) Math.clamp(scale * 0.05, 0.6, 1.4)));
        g.setColor(colors.faded(colors.foreground(), 0.08 + 0.05 * strength));
        g.draw(far);
        g.setColor(colors.faded(colors.foreground(), 0.12 + 0.08 * strength));
        g.draw(between);
        g.setColor(colors.faded(colors.foreground(), 0.17 + 0.13 * strength));
        g.draw(inside);
    }

    private void paintHoveredLinks(Graphics2D g) {
        int from = scene.hovered();
        if (from < 0) {
            return;
        }
        g.setColor(colors.accent());
        g.setStroke(new BasicStroke(1.6f));
        for (int to : map.neighbors(from)) {
            g.draw(new Line2D.Double(xs[from], ys[from], xs[to], ys[to]));
        }
    }

    private void paintShortcuts(Graphics2D g) {
        g.setStroke(dashed(1.4f));
        IntStream.of(scene.selected(), scene.hovered()).distinct().forEach(from -> scene.shortcuts().from(from)
                .forEach(leg -> {
                    g.setColor(colors.wormhole(leg.hubId()));
                    g.draw(new Line2D.Double(xs[from], ys[from], xs[leg.to()], ys[leg.to()]));
                }));
    }

    private static BasicStroke dashed(float thick) {
        return new BasicStroke(thick, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {7, 5}, 0);
    }

    private double holeRadius(int system, int ring) {
        return Math.max(SMALLEST_HOLE_RING, radius(system) + HOLE_RING) + ring * HOLE_RING;
    }

    private void paintWormholes(Graphics2D g) {
        g.setStroke(new BasicStroke(2));
        for (int i : scene.shortcuts().systems()) {
            List<Long> hubs = scene.shortcuts().hubsAt(i);
            for (int ring = 0; ring < hubs.size(); ring++) {
                double radius = holeRadius(i, ring);
                g.setColor(colors.wormhole(hubs.get(ring)));
                g.draw(new Ellipse2D.Double(xs[i] - radius, ys[i] - radius, 2 * radius, 2 * radius));
            }
        }
    }

    private void paintRoute(Graphics2D g) {
        if (scene.route().size() < 2) {
            return;
        }
        Path2D line = new Path2D.Double();
        Path2D holes = new Path2D.Double();
        int last = -1;
        for (int i : scene.route()) {
            boolean hole = last >= 0 && !map.hasGate(last, i);
            if (hole) {
                holes.moveTo(xs[last], ys[last]);
                holes.lineTo(xs[i], ys[i]);
            }
            if (last < 0 || hole) {
                line.moveTo(xs[i], ys[i]);
            } else {
                line.lineTo(xs[i], ys[i]);
            }
            last = i;
        }
        g.setColor(colors.accent());
        g.setStroke(dashed(3));
        g.draw(holes);
        g.setColor(colors.faded(colors.accent(), 0.4));
        g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(line);
        g.setColor(colors.accent());
        g.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(line);
    }

    private void paintOthers(Graphics2D g) {
        for (Way way : scene.others()) {
            g.setColor(colorOf(way));
            g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(line(way, i -> xs[i], i -> ys[i]));
        }
    }

    private Color colorOf(Way other) {
        return other.equals(scene.pointed()) ? colors.accent() : colors.faded(colors.accent(), 0.5);
    }

    static Path2D line(Way way, IntToDoubleFunction x, IntToDoubleFunction y) {
        Path2D line = new Path2D.Double();
        List<Integer> stops = way.stops();
        for (int i = 1; i < stops.size(); i++) {
            Point2D from = new Point2D.Double(x.applyAsDouble(stops.get(i - 1)), y.applyAsDouble(stops.get(i - 1)));
            Point2D to = new Point2D.Double(x.applyAsDouble(stops.get(i)), y.applyAsDouble(stops.get(i)));
            Point2D bend = bend(from, to);
            line.moveTo(from.getX(), from.getY());
            line.quadTo(bend.getX(), bend.getY(), to.getX(), to.getY());
        }
        List<Integer> gates = way.gates();
        for (int i = 1; i < gates.size(); i++) {
            line.moveTo(x.applyAsDouble(gates.get(i - 1)), y.applyAsDouble(gates.get(i - 1)));
            line.lineTo(x.applyAsDouble(gates.get(i)), y.applyAsDouble(gates.get(i)));
        }
        return line;
    }

    private static Point2D bend(Point2D from, Point2D to) {
        double x = to.getX() - from.getX();
        double y = to.getY() - from.getY();
        double side = x < 0 ? -ARCH : ARCH;
        return new Point2D.Double(from.getX() + x / 2 + side * y, from.getY() + y / 2 - side * x);
    }

    private void paintJumps(Graphics2D g) {
        List<Integer> jumps = scene.jumps();
        Path2D arcs = line(new Way(jumps, List.of()), i -> xs[i], i -> ys[i]);
        Path2D arrows = new Path2D.Double();
        for (int i = 1; i < jumps.size(); i++) {
            Point2D from = new Point2D.Double(xs[jumps.get(i - 1)], ys[jumps.get(i - 1)]);
            Point2D to = new Point2D.Double(xs[jumps.get(i)], ys[jumps.get(i)]);
            if (from.distance(to) >= ARROWS_FROM) {
                Point2D bend = bend(from, to);
                addArrow(arrows, (from.getX() + 2 * bend.getX() + to.getX()) / 4,
                        (from.getY() + 2 * bend.getY() + to.getY()) / 4,
                        Math.atan2(to.getY() - from.getY(), to.getX() - from.getX()));
            }
        }
        g.setColor(colors.faded(colors.accent(), 0.35));
        g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arcs);
        g.setColor(colors.accent());
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arcs);
        g.draw(arrows);
    }

    private static void addArrow(Path2D arrows, double x, double y, double direction) {
        double back = 0.75 * Math.PI;
        arrows.moveTo(x + ARROW * Math.cos(direction + back), y + ARROW * Math.sin(direction + back));
        arrows.lineTo(x, y);
        arrows.lineTo(x + ARROW * Math.cos(direction - back), y + ARROW * Math.sin(direction - back));
    }

    private void paintStops(Graphics2D g) {
        scene.others().forEach(way -> way.stops().forEach(stop -> paintStop(g, stop, colorOf(way))));
        scene.stops().forEach(stop -> paintStop(g, stop, colors.accent()));
    }

    private void paintStop(Graphics2D g, int system, Color color) {
        double radius = radius(system) + STOP_RING;
        Ellipse2D ring = new Ellipse2D.Double(xs[system] - radius, ys[system] - radius, 2 * radius, 2 * radius);
        g.setColor(colors.background());
        g.fill(ring);
        paintDot(g, system, radius(system), look.fill(system));
        g.setColor(color);
        g.setStroke(new BasicStroke(2));
        g.draw(ring);
    }

    private void paintRange(Graphics2D g, int[] systems) {
        g.setColor(colors.foreground());
        g.setStroke(new BasicStroke((float) Math.clamp(scale * 0.05, 1, 2)));
        for (int i : systems) {
            if (inRange(i) && !scene.stops().contains(i)) {
                double radius = radius(i) + rangeGap();
                g.draw(new Ellipse2D.Double(xs[i] - radius, ys[i] - radius, 2 * radius, 2 * radius));
            }
        }
    }

    private double rangeGap() {
        return Math.clamp(scale * 0.12, 1, 4);
    }

    private void paintSystems(Graphics2D g, int[] systems) {
        for (int i : systems) {
            if (look.weight(i) > GLOWS_FROM && look.territory(i) == null) {
                paintDot(g, i, 2.1 * radius(i), colors.faded(look.fill(i), 0.3));
            }
        }
        for (int i : systems) {
            paintDot(g, i, radius(i), look.fill(i));
        }
    }

    private void paintDot(Graphics2D g, int system, double radius, Color color) {
        g.setColor(color);
        g.fill(new Ellipse2D.Double(xs[system] - radius, ys[system] - radius, 2 * radius, 2 * radius));
    }

    private void paintAvoided(Graphics2D g) {
        g.setColor(colors.danger());
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i : scene.avoided()) {
            double arm = radius(i) + 2;
            g.draw(new Line2D.Double(xs[i] - arm, ys[i] - arm, xs[i] + arm, ys[i] + arm));
            g.draw(new Line2D.Double(xs[i] - arm, ys[i] + arm, xs[i] + arm, ys[i] - arm));
        }
    }

    private void paint(Graphics2D g, Text text) {
        float x = Math.round(text.area().getX());
        float y = Math.round(text.baseline());
        g.setFont(text.font());
        if (text.pinned()) {
            Rectangle2D room = text.room();
            g.setColor(colors.faded(colors.foreground(), 0.1));
            g.fill(Shapes.box(room.getX(), room.getY(), room.getWidth(), room.getHeight(), 10));
            g.setColor(text.color());
            g.drawString(text.text(), x, y);
            return;
        }
        g.setColor(colors.background());
        for (int side = -1; side <= 1; side += 2) {
            g.drawString(text.text(), x + side, y - 1);
            g.drawString(text.text(), x + side, y + 1);
        }
        g.setColor(text.color());
        g.drawString(text.text(), x, y);
    }

    private void placeRegionNames(Component component) {
        Font font = component.getFont();
        Font large = font.deriveFont(Map.of(TextAttribute.TRACKING, 0.06, TextAttribute.WEIGHT,
                TextAttribute.WEIGHT_SEMIBOLD, TextAttribute.SIZE, (float) Math.clamp(8 + scale, 11, 18)));
        FontMetrics metrics = component.getFontMetrics(large);
        FontMetrics small = component.getFontMetrics(font);
        for (StarMap.Region region : map.regions()) {
            Rectangle2D area = shownArea(region);
            if (area == null) {
                continue;
            }
            String note = scale < NOTES_FROM ? null : look.regionNote(region.id());
            double above = area.getMinY() - metrics.getHeight() - Math.clamp(scale * 0.27, 3, 12);
            double top = note == null ? above : above - small.getHeight();
            boolean pinned = top < EDGE;
            double half = metrics.stringWidth(region.name()) / 2.0 + 2 * EDGE;
            double x = half * 2 > width ? width / 2 : Math.clamp(area.getCenterX(), half, width - half);
            if (place(region.name(), large, metrics, colors.foreground(), x, pinned ? EDGE : top, pinned)
                    && note != null && !pinned) {
                place(note, font, small, colors.muted(), x, top + metrics.getHeight(), false);
            }
        }
    }

    private Rectangle2D shownArea(StarMap.Region region) {
        double left = Double.POSITIVE_INFINITY;
        double top = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        double bottom = Double.NEGATIVE_INFINITY;
        for (int i : region.systems()) {
            if (xs[i] >= 0 && ys[i] >= 0 && xs[i] <= width && ys[i] <= height) {
                left = Math.min(left, xs[i]);
                top = Math.min(top, ys[i]);
                right = Math.max(right, xs[i]);
                bottom = Math.max(bottom, ys[i]);
            }
        }
        return left > right ? null : new Rectangle2D.Double(left, top, right - left, bottom - top);
    }

    private void placeSystemNames(Component component) {
        Font font = component.getFont();
        FontMetrics metrics = component.getFontMetrics(font);
        Color ink = colors.faded(colors.foreground(), 0.85);
        IntStream.of(visible).filter(i -> scale >= NAMES_FROM || priority(i) < 3).boxed()
                .sorted(Comparator.comparingInt(this::priority)
                        .thenComparing(Comparator.comparingDouble(look::weight).reversed()))
                .forEach(i -> {
                    String name = map.system(i).name();
                    Color color = i == scene.selected() ? colors.foreground() : ink;
                    double away = radius(i) + 1 + ring(i);
                    double below = ys[i] + away;
                    double line = metrics.getAscent() + metrics.getDescent() - 1.0;
                    if (place(name, font, metrics, color, xs[i], below, false)) {
                        if (look.value(i) != null && scale >= look.valuesFrom()) {
                            place(look.value(i), font, metrics, colors.muted(), xs[i], below + line, false);
                        }
                    } else if (!place(name, font, metrics, color, xs[i], ys[i] - away - line, false)
                            && priority(i) < 2) {
                        double beside = away + 2 + metrics.stringWidth(name) / 2.0;
                        double middle = ys[i] - line / 2;
                        if (!place(name, font, metrics, color, xs[i] + beside, middle, false)) {
                            place(name, font, metrics, color, xs[i] - beside, middle, false);
                        }
                    }
                });
    }

    private double ring(int system) {
        return system == scene.selected() ? SELECTED_RING : scene.stops().contains(system)
                || scene.others().stream().anyMatch(way -> way.stops().contains(system)) ? STOP_RING
                : scene.shortcuts().systems().contains(system)
                ? holeRadius(system, scene.shortcuts().hubsAt(system).size() - 1) - radius(system)
                : inRange(system) ? rangeGap() : 0;
    }

    private static Set<Integer> endsOfHoles(StarMap map, List<Integer> route) {
        return IntStream.range(1, route.size()).filter(i -> !map.hasGate(route.get(i - 1), route.get(i)))
                .flatMap(i -> IntStream.of(route.get(i - 1), route.get(i))).boxed().collect(Collectors.toSet());
    }

    private int priority(int system) {
        if (system == scene.selected()) {
            return 0;
        }
        List<Integer> route = scene.route();
        if (!route.isEmpty() && (route.getFirst() == system || route.getLast() == system)
                || scene.stops().contains(system) || scene.marked().contains(system)
                || scene.pointed().stops().contains(system) || endsOfHoles.contains(system)) {
            return 1;
        }
        return scale >= HUBS_FROM && (TRADE_HUBS.contains(map.system(system).id())
                || scene.shortcuts().systems().contains(system)) ? 2 : 3;
    }

    private boolean place(String text, Font font, FontMetrics metrics, Color color, double centerX, double top,
                          boolean pinned) {
        double textWidth = metrics.stringWidth(text);
        Rectangle2D area = new Rectangle2D.Double(centerX - textWidth / 2, top, textWidth,
                metrics.getAscent() + metrics.getDescent() - 1.0);
        Text placed = new Text(text, font, color, area, top + metrics.getAscent(), pinned);
        if (texts.stream().anyMatch(other -> other.room().intersects(placed.room()))
                || reserved.stream().anyMatch(other -> other.intersects(placed.room()))) {
            return false;
        }
        texts.add(placed);
        return true;
    }

    static int nearest(StarMap map, StarMapCamera camera, double x, double y, double within) {
        int nearest = -1;
        double best = within;
        for (int i = 0; i < map.size(); i++) {
            double distance = Math.hypot(camera.screenX(map.x(i)) - x, camera.screenY(map.y(i)) - y);
            if (distance < best) {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }
}
