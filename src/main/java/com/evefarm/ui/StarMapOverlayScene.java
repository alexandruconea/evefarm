package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemKills;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Part;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

record StarMapOverlayScene(StarMapCloseUp closeUp, StarMapLook look, int here, Map<Integer, Integer> jumps,
                           Map<Integer, Point2D> places, List<Integer> way, Map<Integer, Integer> lost,
                           Set<Integer> avoided, Crew crew, List<Line> lines, String message) {

    record Crew(long me, Map<Integer, List<Long>> others) {

        static final Crew NOBODY = new Crew(0, Map.of());
    }

    record Words(String text, Color color) {
    }

    record Line(boolean title, List<Words> words) {

        static Line of(String text, Color color) {
            return new Line(false, List.of(new Words(text, color)));
        }
    }

    static final Color INK = Color.WHITE;
    static final Color QUIET = new Color(0xC3CFD4);
    static final Color ACCENT = new Color(0x7FD0E0);
    static final Color DANGER = new Color(0xFF6A5E);
    static final StarMapColors COLORS = new StarMapColors(true, new Color(0x0B1116), INK, QUIET, ACCENT, DANGER,
            new Color(0x0B1116), QUIET);

    static StarMapOverlayScene saying(String message) {
        return withoutMap(List.of(), message);
    }

    private static StarMapOverlayScene withoutMap(List<Line> lines, String message) {
        return new StarMapOverlayScene(null, null, -1, Map.of(), Map.of(), List.of(), Map.of(), Set.of(),
                Crew.NOBODY, lines, message);
    }

    StarMap map() {
        return closeUp == null ? null : closeUp.map();
    }

    StarMapOverlayScene onlyLines() {
        return withoutMap(lines, null);
    }

    StarMapOverlayScene withoutLines() {
        return new StarMapOverlayScene(closeUp, look, here, jumps, places, way, lost, avoided, crew, List.of(),
                message);
    }

    static StarMapOverlayScene of(StarMapCloseUp closeUp, StarMapLook look, int here, List<Integer> way,
                                  Shortcuts shortcuts, Set<Integer> avoided, Crew crew, Live live,
                                  StarMapOverlaySettings settings) {
        StarMap map = closeUp.map();
        Map<Integer, Integer> jumps = around(map, here, settings.get(Amount.JUMPS));
        List<Integer> shownWay = settings.shows(Part.WAY) ? List.copyOf(way) : List.of();
        shownWay.forEach(system -> jumps.putIfAbsent(system, shownWay.indexOf(system)));
        Map<Integer, Integer> lost = new HashMap<>();
        for (int system : jumps.keySet()) {
            int ships = lost(map, live, system);
            if (ships >= settings.get(Amount.DANGER) && settings.shows(Part.LOSSES)) {
                lost.put(system, ships);
            }
        }
        return new StarMapOverlayScene(closeUp, look, here, jumps,
                closeUp.places(here, jumps.keySet(), shownWay), shownWay, lost,
                settings.shows(Part.AVOIDED) ? avoided : Set.of(),
                settings.shows(Part.OTHERS) ? crew : new Crew(crew.me(), Map.of()),
                lines(map, here, way, shortcuts, live, settings), null);
    }

    static Map<Integer, Integer> around(StarMap map, int here, int most) {
        Map<Integer, Integer> jumps = new LinkedHashMap<>(Map.of(here, 0));
        Deque<Integer> next = new ArrayDeque<>(List.of(here));
        while (!next.isEmpty()) {
            int from = next.poll();
            int away = jumps.get(from) + 1;
            for (int to : map.neighbors(from)) {
                if (away <= most && jumps.putIfAbsent(to, away) == null) {
                    next.add(to);
                }
            }
        }
        return jumps;
    }

    private static int lost(StarMap map, Live live, int system) {
        return live.kills().getOrDefault(map.system(system).id(), SystemKills.NONE).ships();
    }

    private static List<Line> lines(StarMap map, int here, List<Integer> way, Shortcuts shortcuts,
                                    Live live, StarMapOverlaySettings settings) {
        List<Line> lines = new ArrayList<>();
        StarSystem system = map.system(here);
        if (settings.shows(Part.SYSTEM)) {
            lines.add(new Line(true, List.of(new Words(system.name(), INK),
                    new Words("  " + system.securityText(), COLORS.security(system.security())))));
        }
        if (settings.shows(Part.REGION)) {
            lines.add(Line.of(system.constellation() + "  ·  " + system.region(), QUIET));
        }
        if (settings.shows(Part.WAY) && way.size() > 1) {
            int left = shortcuts.jumps(way);
            lines.add(Line.of(jumps(left) + " to " + map.system(way.getLast()).name()
                    + next(map, way, shortcuts, left), ACCENT));
        }
        if (settings.shows(Part.DANGER_AHEAD)) {
            int least = settings.get(Amount.DANGER);
            int lostHere = lost(map, live, here);
            if (lostHere >= least) {
                lines.add(Line.of(ships(lostHere) + " lost here in the last hour", DANGER));
            }
            for (int ahead = 1; ahead < way.size(); ahead++) {
                int lost = lost(map, live, way.get(ahead));
                if (lost >= least) {
                    lines.add(Line.of(ships(lost) + " lost in " + map.system(way.get(ahead)).name() + ", "
                            + jumps(shortcuts.jumps(way.subList(0, ahead + 1))) + " ahead", DANGER));
                    break;
                }
            }
        }
        return lines;
    }

    private static String next(StarMap map, List<Integer> way, Shortcuts shortcuts, int left) {
        String next = map.system(way.get(1)).name();
        return shortcuts.leg(way.get(0), way.get(1)).map(leg -> "  ·  next wormhole "
                        + leg.holes().getFirst().signatureIn(map.system(way.get(0)).id()) + " to "
                        + (leg.isThroughHub() ? leg.hub() : next))
                .orElse(left == 1 ? "" : "  ·  next " + next);
    }

    static String jumps(int count) {
        return count == 1 ? "1 jump" : count + " jumps";
    }

    private static String ships(int count) {
        return count == 1 ? "1 ship" : count + " ships";
    }

    private Point2D shift(StarMapOverlayScene before) {
        int common = before.places().containsKey(here) ? here : before.here();
        Point2D then = before.places().get(common);
        Point2D now = places.getOrDefault(common, then);
        return new Point2D.Double(now.getX() - then.getX(), now.getY() - then.getY());
    }

    private static Point2D moved(Point2D place, Point2D shift) {
        return new Point2D.Double(place.getX() + shift.getX(), place.getY() + shift.getY());
    }

    Point2D wayBack(StarMapOverlayScene before) {
        Point2D left = moved(before.places().get(before.here()), shift(before));
        Point2D now = places.get(here);
        return new Point2D.Double(left.getX() - now.getX(), left.getY() - now.getY());
    }

    StarMapOverlayScene arrivingFrom(StarMapOverlayScene before, double rest) {
        Point2D shift = shift(before);
        Map<Integer, Integer> both = new LinkedHashMap<>(jumps);
        before.jumps().forEach((system, away) -> both.merge(system, away, Math::min));
        Map<Integer, Point2D> moving = new LinkedHashMap<>(places);
        before.places().forEach((system, place) -> moving.merge(system, moved(place, shift), (now, then) ->
                new Point2D.Double(now.getX() + (then.getX() - now.getX()) * rest,
                        now.getY() + (then.getY() - now.getY()) * rest)));
        return new StarMapOverlayScene(closeUp, look, here, both, moving, way, lost, avoided, crew, lines, message);
    }
}
