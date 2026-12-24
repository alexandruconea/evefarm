package com.evefarm.ui;

import com.evefarm.model.JumpDrive;
import com.evefarm.model.JumpShip;
import com.evefarm.model.JumpTrip;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.service.JumpPlanner;
import com.evefarm.service.JumpPlanner.Choice;
import com.evefarm.service.JumpPlanner.Stops;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.JumpPlanner.Wish;
import com.evefarm.ui.StarMapFacts.Fact;

import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class StarMapJumps {

    private static final int NOTHING = -1;

    private StarMap map = new StarMap(List.of(), List.of(), List.of());
    private Set<Integer> avoided = Set.of();
    private Set<Integer> incursions = Set.of();
    private StarSystem from;
    private StarSystem to;
    private StarSystem entry;
    private List<StarSystem> through = List.of();
    private JumpDrive drive;
    private Stops stops = Stops.PREFER_STATIONS;
    private int fatigue;
    private List<Way> ways = List.of();
    private List<StarSystem> picked = List.of();
    private Way way = Way.NONE;
    private JumpTrip trip = JumpTrip.NONE;
    private int opened = NOTHING;
    private StarSystem openedSystem;

    void surroundings(StarMap newMap, Set<Integer> newAvoided, Set<Integer> newIncursions) {
        if (newMap == map && newAvoided.equals(avoided) && newIncursions.equals(incursions)) {
            return;
        }
        if (newMap != map) {
            map = newMap;
            from = known(from);
            to = known(to);
            entry = known(entry);
            through = through.stream().map(this::known).filter(Objects::nonNull).toList();
            picked = picked.stream().map(this::known).filter(Objects::nonNull).toList();
        }
        avoided = newAvoided;
        incursions = newIncursions;
        plan();
    }

    private StarSystem known(StarSystem system) {
        return system == null ? null : map.find(system.id()).orElse(null);
    }

    void fly(JumpDrive newDrive, Stops newStops, int newFatigue) {
        drive = newDrive;
        stops = newStops;
        fatigue = newFatigue;
        plan();
    }

    void travel(StarSystem start, StarSystem destination) {
        if (!Objects.equals(start, from) || !Objects.equals(destination, to)) {
            from = start;
            to = destination;
            forgetStops();
            plan();
        }
    }

    void swap() {
        StarSystem start = to;
        to = from;
        from = start;
        entry = null;
        through = through.reversed();
        picked = picked.reversed();
        plan();
    }

    void clear() {
        from = null;
        to = null;
        forgetStops();
        plan();
    }

    private void forgetStops() {
        entry = null;
        through = List.of();
        picked = List.of();
        open(NOTHING);
    }

    void take(Way other) {
        picked = other.equals(ways.getFirst()) ? List.of() : between(other);
        follow(other);
    }

    List<StarSystem> between(Way other) {
        return systems(other.stops().size() > 1 ? other.stops() : other.gates()).stream()
                .filter(system -> !system.equals(from) && !system.equals(to)).toList();
    }

    void goThrough(StarSystem system) {
        if (canGoThrough(system)) {
            through = systems(JumpPlanner.throughAlso(map, wish(), map.indexOf(system.id())));
            plan();
            picked = picked.isEmpty() ? picked : between(way);
        }
    }

    boolean canGoThrough(StarSystem system) {
        return isComplete() && whyNotThrough(system) == null;
    }

    String whyNotThrough(StarSystem system) {
        if (!isComplete()) {
            return "Choose the start and the destination first";
        }
        if (!JumpPlanner.takesCyno(system)) {
            return "No cynosural field can be lit in " + system.name();
        }
        return system.equals(from) || system.equals(to) || chosen().contains(system)
                ? system.name() + " is already on the way" : null;
    }

    void leaveOut(StarSystem system) {
        through = without(system, through);
        picked = without(system, picked);
        entry = system.equals(entry) ? null : entry;
        plan();
    }

    private static List<StarSystem> without(StarSystem system, List<StarSystem> stops) {
        return stops.stream().filter(stop -> !stop.equals(system)).toList();
    }

    void toggle(int stop) {
        open(stop == opened ? NOTHING : stop);
    }

    void keepOpen(Runnable change) {
        int stop = opened;
        change.run();
        if (opened == NOTHING) {
            open(stop);
        }
    }

    int opened() {
        return opened;
    }

    private void open(int stop) {
        opened = stop < way.stops().size() ? stop : NOTHING;
        openedSystem = opened == NOTHING ? null : map.system(way.stops().get(opened));
    }

    void pin() {
        use(way.stops().get(opened));
    }

    void use(int system) {
        List<Integer> planned = way.stops();
        boolean isEntry = opened == planned.size() - 1;
        List<StarSystem> before = through;
        through = IntStream.range(1, planned.size())
                .filter(i -> i == opened ? !isEntry : before.contains(map.system(planned.get(i))))
                .mapToObj(i -> map.system(i == opened ? system : planned.get(i))).toList();
        picked = picked.isEmpty() ? picked : between(way).stream()
                .map(stop -> stop.equals(openedSystem) ? map.system(system) : stop).toList();
        entry = isEntry ? map.system(system) : entry;
        plan();
        open(way.stops().indexOf(system));
    }

    private List<StarSystem> systems(List<Integer> indexes) {
        return indexes.stream().map(map::system).toList();
    }

    List<Integer> places() {
        return way.isEmpty() ? Stream.concat(Stream.concat(Stream.ofNullable(from), chosen().stream()),
                Stream.ofNullable(to)).map(place -> map.indexOf(place.id())).toList() : way.stops();
    }

    List<StarSystem> chosen() {
        return Stream.concat(through.stream(), Stream.ofNullable(entry)).toList();
    }

    boolean canChange(int stop) {
        return stop > 0 && (stop < way.stops().size() - 1 || way.endsThroughGates());
    }

    List<Choice> choices() {
        List<Integer> planned = way.stops();
        return !canChange(opened) ? List.of() : JumpPlanner.choices(map, wish(), planned.get(opened - 1),
                opened == planned.size() - 1 ? JumpPlanner.NONE : planned.get(opened + 1));
    }

    BitSet rings() {
        if (!canChange(opened)) {
            return inRange();
        }
        BitSet rings = new BitSet();
        choices().forEach(choice -> rings.set(choice.system()));
        rings.clear(way.stops().get(opened));
        return rings;
    }

    int[] focus() {
        BitSet inRange = inRange();
        IntStream places = inRange != null ? IntStream.concat(IntStream.of(map.indexOf(from.id())), inRange.stream())
                : opened == NOTHING ? ways.stream().flatMap(each -> Stream.concat(each.stops().stream(),
                each.gates().stream())).mapToInt(Integer::intValue).distinct()
                : IntStream.rangeClosed(Math.max(0, opened - 1), Math.min(way.stops().size() - 1, opened + 1))
                .map(way.stops()::get);
        return places.toArray();
    }

    private void plan() {
        ways = !isComplete() || obstacle() != null ? List.of()
                : JumpPlanner.ways(map, wish(), picked.stream().map(stop -> map.indexOf(stop.id())).toList());
        follow((picked.isEmpty() ? ways.stream().findFirst()
                : ways.stream().min(Comparator.comparingDouble(this::awayFromPicked))).orElse(Way.NONE));
    }

    private double awayFromPicked(Way other) {
        return between(other).stream()
                .mapToDouble(stop -> picked.stream().mapToDouble(stop::lightYearsTo).min().orElseThrow()).average()
                .orElse(Double.POSITIVE_INFINITY);
    }

    private void follow(Way newWay) {
        way = newWay;
        trip = trip(way);
        if (openedSystem != null) {
            List<Integer> planned = way.stops();
            int system = map.indexOf(openedSystem.id());
            open(opened < planned.size() && planned.get(opened) == system ? opened : planned.indexOf(system));
        }
    }

    JumpTrip trip(Way other) {
        List<Integer> planned = other.stops();
        return other.isEmpty() ? JumpTrip.NONE : JumpTrip.of(drive, IntStream.range(1, planned.size())
                .mapToObj(i -> map.system(planned.get(i - 1)).lightYearsTo(map.system(planned.get(i)))).toList(),
                fatigue);
    }

    private Wish wish() {
        return new Wish(map.indexOf(from.id()), through.stream().map(stop -> map.indexOf(stop.id())).toList(),
                map.indexOf(to.id()), entry == null ? JumpPlanner.NONE : map.indexOf(entry.id()), drive.range(), stops,
                avoided, jammed());
    }

    private boolean isComplete() {
        return drive != null && from != null && to != null;
    }

    private String obstacle() {
        if (from.equals(to)) {
            return "You are already in " + to.name() + ".";
        }
        JumpShip ship = drive.ship();
        if (!ship.allowedInHighSecurity() && from.isHighSecurity()) {
            return "The " + ship.name() + " isn't allowed in high security space, so it can't leave from "
                    + from.name() + ".";
        }
        if (!ship.allowedInHighSecurity() && to.isHighSecurity()) {
            return "The " + ship.name() + " isn't allowed in high security space, so it can't go to " + to.name()
                    + ".";
        }
        if (!to.isHighSecurity() && !JumpPlanner.takesCyno(to)) {
            return "Nothing can jump to " + to.name() + ", because no cynosural field can be lit there.";
        }
        return null;
    }

    String problem() {
        if (!isComplete()) {
            return null;
        }
        String obstacle = obstacle();
        if (obstacle != null || !way.isEmpty()) {
            return obstacle;
        }
        return "There is no way there in jumps of up to " + JumpText.range(drive.range())
                + (stops == Stops.ONLY_STATIONS ? " with a station at every stop" : "")
                + (chosen().isEmpty() ? "" : " through the stops you chose")
                + (avoided.isEmpty() ? "" : " around the systems you avoid") + ".";
    }

    BitSet inRange() {
        return drive == null || from == null || to != null ? null
                : JumpPlanner.inRange(map, map.indexOf(from.id()), drive.range());
    }

    StarMap map() {
        return map;
    }

    StarSystem from() {
        return from;
    }

    StarSystem to() {
        return to;
    }

    JumpShip ship() {
        return drive == null ? null : drive.ship();
    }

    List<Way> ways() {
        return ways;
    }

    List<Way> others() {
        return opened != NOTHING ? List.of() : ways.stream().filter(other -> !other.equals(way)).toList();
    }

    Way way() {
        return way;
    }

    JumpTrip trip() {
        return trip;
    }

    List<Fact> distances(int system) {
        if (!canChange(opened)) {
            return from == null ? List.of() : distance("From ", from, system).toList();
        }
        return Stream.concat(distance("From ", map.system(way.stops().get(opened - 1)), system),
                way.stops().stream().skip(opened + 1L).limit(1)
                        .flatMap(next -> distance("To ", map.system(next), system))).toList();
    }

    private Stream<Fact> distance(String side, StarSystem place, int system) {
        StarSystem there = map.system(system);
        return place.equals(there) ? Stream.empty()
                : Stream.of(new Fact(side + place.name(), JumpText.distance(place.lightYearsTo(there))));
    }

    private Set<Integer> jammed() {
        return drive.ship().jumpsToCovertCynos() ? Set.of() : incursions;
    }

    boolean isJammed(int system) {
        return drive != null && jammed().contains(system);
    }
}
