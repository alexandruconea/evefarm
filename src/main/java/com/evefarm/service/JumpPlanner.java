package com.evefarm.service;

import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

public final class JumpPlanner {

    public static final int NONE = -1;
    private static final Set<Long> NO_CYNO_REGIONS = Set.of(10_000_070L, 10_001_000L);
    private static final int GATES_WORTH_A_JUMP = 4;
    private static final double GATE = 1_000_000;
    private static final double NO_STATION = 1_000;
    private static final int MOST_WAYS = 3;
    private static final double[] ELSEWHERE = {0.4, 0.25};
    private static final double ROUNDING = 1.000001;

    public enum Stops {
        ANYWHERE("Any system"),
        PREFER_STATIONS("Stations if possible"),
        ONLY_STATIONS("Only stations");

        private final String label;

        Stops(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record Wish(int from, List<Integer> through, int to, int entry, double range, Stops stops,
                       Set<Integer> avoided, Set<Integer> jammed) {
    }

    public record Way(List<Integer> stops, List<Integer> gates) {

        public static final Way NONE = new Way(List.of(), List.of());

        public boolean isEmpty() {
            return stops.isEmpty();
        }

        public boolean endsThroughGates() {
            return gates.size() > 1;
        }

        private int gatesWorth() {
            return (stops.size() - 1) * GATES_WORTH_A_JUMP + gates.size() - 1;
        }
    }

    public record Choice(int system, double lightYears, int gates) {
    }

    private final StarMap map;
    private final Wish wish;
    private final double[] xs;
    private final double[] ys;
    private final double[] zs;
    private final boolean[] stations;
    private final boolean[] open;
    private final int[] gatesLeft;
    private final int[] nextGate;

    private JumpPlanner(StarMap map, Wish wish) {
        this.map = map;
        this.wish = wish;
        xs = lightYears(StarSystem::x);
        ys = lightYears(StarSystem::y);
        zs = lightYears(StarSystem::z);
        stations = new boolean[map.size()];
        open = new boolean[map.size()];
        for (int i = 0; i < map.size(); i++) {
            stations[i] = !map.stationsIn(map.system(i).id()).isEmpty();
            open[i] = takesCyno(map.system(i)) && !wish.avoided().contains(i) && !wish.jammed().contains(i)
                    && (stations[i] || wish.stops() != Stops.ONLY_STATIONS);
        }
        gatesLeft = nowhere();
        nextGate = nowhere();
        if (map.system(wish.to()).isHighSecurity()) {
            walkThroughHighSecurity();
        }
    }

    public static List<Way> ways(StarMap map, Wish wish, List<Integer> preferred) {
        return new JumpPlanner(map, wish).ways(preferred);
    }

    public static List<Integer> throughAlso(StarMap map, Wish wish, int stop) {
        return new JumpPlanner(map, wish).throughAlso(stop);
    }

    public static List<Choice> choices(StarMap map, Wish wish, int before, int after) {
        return new JumpPlanner(map, wish).choices(before, after);
    }

    public static boolean takesCyno(StarSystem system) {
        return !system.isHighSecurity() && !NO_CYNO_REGIONS.contains(system.regionId());
    }

    public static BitSet inRange(StarMap map, int from, double lightYears) {
        BitSet reachable = new BitSet(map.size());
        StarSystem origin = map.system(from);
        for (int i = 0; i < map.size(); i++) {
            StarSystem system = map.system(i);
            if (i != from && takesCyno(system) && origin.lightYearsTo(system) <= lightYears) {
                reachable.set(i);
            }
        }
        return reachable;
    }

    private double[] lightYears(ToDoubleFunction<StarSystem> meters) {
        return map.systems().stream().mapToDouble(meters).map(value -> value / StarSystem.METERS_PER_LIGHT_YEAR)
                .toArray();
    }

    private double lightYears(int from, int to) {
        return Math.sqrt(squared(from, to));
    }

    private double squared(int from, int to) {
        double x = xs[from] - xs[to];
        double y = ys[from] - ys[to];
        double z = zs[from] - zs[to];
        return x * x + y * y + z * z;
    }

    private int[] nowhere() {
        return IntStream.generate(() -> NONE).limit(map.size()).toArray();
    }

    private void walkThroughHighSecurity() {
        ArrayDeque<Integer> waiting = new ArrayDeque<>(List.of(wish.to()));
        gatesLeft[wish.to()] = 0;
        while (!waiting.isEmpty()) {
            int system = waiting.poll();
            for (int neighbor : map.neighbors(system)) {
                if (gatesLeft[neighbor] == NONE && !wish.avoided().contains(neighbor)) {
                    gatesLeft[neighbor] = gatesLeft[system] + 1;
                    nextGate[neighbor] = system;
                    if (map.system(neighbor).isHighSecurity()) {
                        waiting.add(neighbor);
                    }
                }
            }
        }
    }

    private List<Way> ways(List<Integer> preferred) {
        Way best = plan(wish.through());
        if (best.isEmpty()) {
            return List.of();
        }
        List<Way> ways = new ArrayList<>(List.of(best));
        if (!preferred.isEmpty()
                && preferred.stream().filter(wish.through()::contains).toList().equals(wish.through())) {
            add(ways, plan(preferred.stream().filter(stop -> open[stop] || wish.through().contains(stop)).toList()));
        }
        for (double share : ELSEWHERE) {
            boolean found = true;
            while (found && ways.size() < MOST_WAYS) {
                found = add(ways, planAwayFrom(ways, share * wish.range()));
            }
        }
        ways.subList(1, ways.size()).sort(Comparator.comparingInt(Way::gatesWorth)
                .thenComparingDouble(this::lightYears));
        return List.copyOf(ways);
    }

    private static boolean add(List<Way> ways, Way other) {
        return !other.isEmpty() && other.gatesWorth() <= ways.getFirst().gatesWorth() + GATES_WORTH_A_JUMP
                && !ways.contains(other) && ways.add(other);
    }

    private Way planAwayFrom(List<Way> ways, double lightYears) {
        boolean[] before = open.clone();
        for (Way way : ways) {
            way.stops().stream().skip(1).filter(stop -> stop != wish.to() && stop != wish.entry()
                    && !wish.through().contains(stop)).forEach(stop -> closeAround(stop, lightYears));
        }
        Way other = plan(wish.through());
        System.arraycopy(before, 0, open, 0, open.length);
        return other;
    }

    private void closeAround(int stop, double lightYears) {
        for (int system = 0; system < open.length; system++) {
            open[system] &= lightYears(stop, system) > lightYears;
        }
    }

    private double lightYears(Way way) {
        return IntStream.range(1, way.stops().size())
                .mapToDouble(i -> lightYears(way.stops().get(i - 1), way.stops().get(i))).sum();
    }

    private Way plan(List<Integer> through) {
        List<Integer> stops = new ArrayList<>(List.of(wish.from()));
        if (jump(through, stops) == Double.POSITIVE_INFINITY) {
            return Way.NONE;
        }
        List<Integer> gates = new ArrayList<>();
        for (int system = stops.getLast(); system != NONE; system = nextGate[system]) {
            gates.add(system);
        }
        return new Way(List.copyOf(stops), List.copyOf(gates));
    }

    private List<Integer> throughAlso(int stop) {
        List<Integer> best = null;
        double least = Double.POSITIVE_INFINITY;
        for (int place = wish.through().size(); place >= 0; place--) {
            List<Integer> through = new ArrayList<>(wish.through());
            through.add(place, stop);
            double cost = jump(through, new ArrayList<>(List.of(wish.from())));
            if (best == null || cost < least) {
                best = through;
                least = cost;
            }
        }
        return best;
    }

    private double jump(List<Integer> through, List<Integer> stops) {
        double cost = 0;
        for (int stop : through) {
            cost += jumpTo(stop, stops);
        }
        int entry = wish.entry() != NONE && gatesLeft[wish.entry()] != NONE ? wish.entry() : NONE;
        return cost + jumpTo(map.system(wish.to()).isHighSecurity() ? entry : wish.to(), stops);
    }

    private double jumpTo(int target, List<Integer> stops) {
        double[] costs = new double[map.size()];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        costs[stops.getLast()] = 0;
        int[] previous = nowhere();
        int[] last = {stops.getLast()};
        int end = NONE;
        double best = Double.POSITIVE_INFINITY;
        for (int jumps = 0; last.length > 0 && jumps * GATES_WORTH_A_JUMP * GATE < best; jumps++) {
            if (jumps > 0) {
                last = reachedFrom(last, target, costs, previous);
            }
            for (int system : last) {
                if (target == NONE ? gatesLeft[system] == NONE : system != target) {
                    continue;
                }
                int gates = jumps * GATES_WORTH_A_JUMP + (target == NONE ? gatesLeft[system] : 0);
                if (gates * GATE + costs[system] < best) {
                    best = gates * GATE + costs[system];
                    end = system;
                }
            }
        }
        int before = stops.size();
        for (int system = end; system != NONE && previous[system] != NONE; system = previous[system]) {
            stops.add(before, system);
        }
        return best;
    }

    private int[] reachedFrom(int[] last, int target, double[] costs, int[] previous) {
        if (target != NONE && takesCyno(map.system(target)) && isReached(target, last, costs, previous)) {
            return new int[] {target};
        }
        return IntStream.range(0, costs.length).filter(system -> open[system]
                && costs[system] == Double.POSITIVE_INFINITY && isReached(system, last, costs, previous)).toArray();
    }

    private boolean isReached(int system, int[] last, double[] costs, int[] previous) {
        double extra = stations[system] || wish.stops() == Stops.ANYWHERE ? 0 : NO_STATION;
        double farthest = wish.range() * wish.range() * ROUNDING;
        for (int from : last) {
            if (squared(from, system) > farthest) {
                continue;
            }
            double distance = lightYears(from, system);
            if (distance <= wish.range() && costs[from] + distance + extra < costs[system]) {
                costs[system] = costs[from] + distance + extra;
                previous[system] = from;
            }
        }
        return previous[system] != NONE;
    }

    private List<Choice> choices(int before, int after) {
        List<Choice> choices = new ArrayList<>();
        for (int system = 0; system < map.size(); system++) {
            double lightYears = lightYears(before, system);
            if (!open[system] || system == before || system == after || lightYears > wish.range()) {
                continue;
            }
            if (after == NONE && gatesLeft[system] != NONE) {
                choices.add(new Choice(system, lightYears, gatesLeft[system]));
            } else if (after != NONE && lightYears(system, after) <= wish.range()) {
                choices.add(new Choice(system, lightYears + lightYears(system, after), 0));
            }
        }
        choices.sort(Comparator.comparingInt(Choice::gates)
                .thenComparing(choice -> wish.stops() != Stops.ANYWHERE && !stations[choice.system()])
                .thenComparingDouble(Choice::lightYears));
        return choices;
    }
}
