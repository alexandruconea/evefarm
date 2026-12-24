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

    public static Way plan(StarMap map, Wish wish) {
        return new JumpPlanner(map, wish).plan();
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
        double x = xs[from] - xs[to];
        double y = ys[from] - ys[to];
        double z = zs[from] - zs[to];
        return Math.sqrt(x * x + y * y + z * z);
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

    private Way plan() {
        List<Integer> stops = new ArrayList<>(List.of(wish.from()));
        if (jump(wish.through(), stops) == Double.POSITIVE_INFINITY) {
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
        List<Integer> last = List.of(stops.getLast());
        int end = NONE;
        double best = Double.POSITIVE_INFINITY;
        for (int jumps = 0; !last.isEmpty() && jumps * GATES_WORTH_A_JUMP * GATE < best; jumps++) {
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

    private List<Integer> reachedFrom(List<Integer> last, int target, double[] costs, int[] previous) {
        List<Integer> reached = new ArrayList<>();
        for (int system = 0; system < costs.length; system++) {
            if (costs[system] < Double.POSITIVE_INFINITY
                    || !open[system] && (system != target || !takesCyno(map.system(system)))) {
                continue;
            }
            double extra = stations[system] || wish.stops() == Stops.ANYWHERE ? 0 : NO_STATION;
            for (int from : last) {
                double distance = lightYears(from, system);
                if (distance <= wish.range() && costs[from] + distance + extra < costs[system]) {
                    costs[system] = costs[from] + distance + extra;
                    previous[system] = from;
                }
            }
            if (previous[system] != NONE) {
                reached.add(system);
            }
        }
        return reached;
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
