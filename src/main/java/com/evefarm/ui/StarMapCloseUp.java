package com.evefarm.ui;

import com.evefarm.model.StarMap;

import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class StarMapCloseUp {

    static final double LONGEST = 4;
    private static final double[] LENGTHS = {1.3, 1.6, 2, 2.5};
    private static final int TURN = 15;
    private static final int HALF_CIRCLE = 180;
    private static final double COST_OF_LENGTH = 0.25;
    private static final double COST_OF_HALF_CIRCLE = 0.3;
    private static final double COST_OF_CROSSING = 0.5;
    private static final double BETWEEN_SYSTEMS = 0.85;
    private static final double BESIDE_A_GATE = 0.42;
    private static final int NEARBY = 6;

    private record Gate(Line2D line, Point2D part) {
    }

    private record Wanted(int here, Set<Integer> shown, List<Integer> way) {
    }

    private final StarMap map;
    private final Map<Long, Point2D> steps = new HashMap<>();
    private Wanted last;
    private Map<Integer, Point2D> lastPlaces;

    StarMapCloseUp(StarMap map) {
        this.map = map;
    }

    StarMap map() {
        return map;
    }

    Map<Integer, Point2D> places(int here, Set<Integer> shown, List<Integer> way) {
        Wanted wanted = new Wanted(here, Set.copyOf(shown), way);
        if (!wanted.equals(last)) {
            last = wanted;
            lastPlaces = Collections.unmodifiableMap(arrange(here, shown, way));
        }
        return lastPlaces;
    }

    private Map<Integer, Point2D> arrange(int here, Set<Integer> shown, List<Integer> way) {
        Drawing drawing = new Drawing(here);
        drawing.spread(List.of(here), shown);
        drawing.cross(Set.copyOf(way));
        drawing.cross(shown);
        return drawing.places;
    }

    boolean isLong(int from, int to) {
        return Point2D.distance(map.x(from), map.y(from), map.x(to), map.y(to)) > LONGEST;
    }

    Point2D step(int from, int to) {
        if (!isLong(from, to)) {
            return new Point2D.Double(map.x(to) - map.x(from), map.y(to) - map.y(from));
        }
        return from < to ? steps.computeIfAbsent((long) from << Integer.SIZE | to, gate -> bestStep(from, to))
                : back(step(to, from));
    }

    private static Point2D back(Point2D step) {
        return new Point2D.Double(-step.getX(), -step.getY());
    }

    private Point2D bestStep(int from, int to) {
        Map<Integer, Double> before = nearby(from);
        Map<Integer, Double> beyond = nearby(to);
        double all = sum(before.values()) + sum(beyond.values());
        double straight = Math.atan2(map.y(to) - map.y(from), map.x(to) - map.x(from));
        double most = Double.NEGATIVE_INFINITY;
        Point2D best = null;
        for (double length : LENGTHS) {
            for (int turn = 0; turn < 2 * HALF_CIRCLE; turn += TURN) {
                double angle = turn / TURN % 2 == 0 ? turn / 2.0 : -(turn + TURN) / 2.0;
                double cost = COST_OF_LENGTH * length + COST_OF_HALF_CIRCLE * Math.abs(angle) / HALF_CIRCLE;
                if (all - cost > most) {
                    double direction = straight + Math.toRadians(angle);
                    Point2D step = new Point2D.Double(length * Math.cos(direction), length * Math.sin(direction));
                    double worth = seen(from, before, to, beyond, step) + seen(to, beyond, from, before, back(step))
                            - cost;
                    if (worth > most) {
                        most = worth;
                        best = step;
                    }
                }
            }
        }
        return best;
    }

    private static double sum(Collection<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).sum();
    }

    private Map<Integer, Double> nearby(int system) {
        Map<Integer, Double> weights = new HashMap<>(Map.of(system, 1.0));
        List<Integer> last = List.of(system);
        for (int jumps = 1; jumps <= NEARBY; jumps++) {
            List<Integer> next = new ArrayList<>();
            for (int from : last) {
                for (int to : map.neighbors(from)) {
                    if (!isLong(from, to) && weights.putIfAbsent(to, 1.0 / (1 + jumps)) == null) {
                        next.add(to);
                    }
                }
            }
            last = next;
        }
        return weights;
    }

    private double seen(int from, Map<Integer, Double> before, int to, Map<Integer, Double> beyond, Point2D step) {
        Drawing drawing = new Drawing(from);
        drawing.spread(List.of(from), before.keySet());
        double crossed = COST_OF_CROSSING * drawing.crossed(from, step);
        return drawing.add(from, to, step, beyond.keySet()).stream().mapToDouble(beyond::get).sum() - crossed;
    }

    private final class Drawing {

        private final Map<Integer, Point2D> places = new LinkedHashMap<>();
        private final Map<Integer, Point2D> parts = new HashMap<>();
        private final List<Gate> gates = new ArrayList<>();

        private Drawing(int start) {
            put(start, new Point2D.Double());
        }

        private Point2D place(int system, Point2D part) {
            return new Point2D.Double(map.x(system) + part.getX(), map.y(system) + part.getY());
        }

        private void put(int system, Point2D part) {
            Point2D place = place(system, part);
            for (int near : map.neighbors(system)) {
                Point2D other = places.get(near);
                if (other != null && other.distance(place) <= LONGEST) {
                    gates.add(new Gate(new Line2D.Double(other, place), parts.get(near) == part ? part : null));
                }
            }
            places.put(system, place);
            parts.put(system, part);
        }

        private boolean hasRoom(int from, int system, Point2D part) {
            Point2D place = place(system, part);
            Map<Integer, Line2D> lines = new HashMap<>();
            for (int near : map.neighbors(system)) {
                if (near == from || parts.get(near) == part) {
                    lines.put(near, new Line2D.Double(places.get(near), place));
                }
            }
            return gates.stream().allMatch(gate -> gate.part() == part
                    || gate.line().ptSegDist(place) >= BESIDE_A_GATE)
                    && places.entrySet().stream().allMatch(other -> parts.get(other.getKey()) == part
                    || other.getValue().distance(place) >= BETWEEN_SYSTEMS
                    && lines.entrySet().stream().allMatch(line -> line.getKey().equals(other.getKey())
                    || line.getValue().ptSegDist(other.getValue()) >= BESIDE_A_GATE));
        }

        private long crossed(int from, Point2D step) {
            Point2D start = places.get(from);
            Line2D line = new Line2D.Double(start.getX(), start.getY(), start.getX() + step.getX(),
                    start.getY() + step.getY());
            return gates.stream().map(Gate::line).filter(gate -> !gate.getP1().equals(start)
                    && !gate.getP2().equals(start) && gate.intersectsLine(line)).count();
        }

        private List<Integer> spread(Collection<Integer> from, Set<Integer> allowed) {
            List<Integer> added = new ArrayList<>();
            Deque<Integer> next = new ArrayDeque<>(from);
            while (!next.isEmpty()) {
                int system = next.poll();
                Point2D part = parts.get(system);
                for (int near : map.neighbors(system)) {
                    if (allowed.contains(near) && !places.containsKey(near) && !isLong(system, near)
                            && hasRoom(system, near, part)) {
                        put(near, part);
                        next.add(near);
                        added.add(near);
                    }
                }
            }
            return added;
        }

        private List<Integer> add(int from, int to, Point2D step, Set<Integer> allowed) {
            Point2D start = places.get(from);
            Point2D part = new Point2D.Double(start.getX() + step.getX() - map.x(to),
                    start.getY() + step.getY() - map.y(to));
            if (!hasRoom(from, to, part)) {
                return List.of();
            }
            put(to, part);
            List<Integer> added = new ArrayList<>(List.of(to));
            added.addAll(spread(List.of(to), allowed));
            return added;
        }

        private void cross(Set<Integer> allowed) {
            spread(List.copyOf(places.keySet()), allowed);
            Deque<Integer> next = new ArrayDeque<>(places.keySet());
            while (!next.isEmpty()) {
                int system = next.poll();
                for (int near : map.neighbors(system)) {
                    if (allowed.contains(near) && !places.containsKey(near) && isLong(system, near)) {
                        next.addAll(add(system, near, step(system, near), allowed));
                    }
                }
            }
        }
    }
}
