package com.evefarm.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

public final class StarMap {

    private static final double METERS_BETWEEN_SYSTEMS = 6.0e15;

    public record Gate(long from, long to) {
    }

    public record Owner(long corporationId, String corporation, Long factionId, String faction) {
    }

    public record Station(long id, long systemId, String name, Long typeId, Owner owner,
                          Set<StationService> services) {
    }

    public record Link(int from, int to, boolean sameConstellation, boolean sameRegion) {
    }

    public record Region(long id, String name, int[] systems) {
    }

    public enum Kind { SYSTEM, CONSTELLATION, REGION }

    public record Place(Kind kind, long id, String name, String detail) {
    }

    private final List<StarSystem> systems;
    private final List<Station> stations;
    private final double[] xs;
    private final double[] ys;
    private final double width;
    private final double height;
    private final Map<Long, Integer> indexes = new HashMap<>();
    private final Map<String, StarSystem> byName = new HashMap<>();
    private final int[][] neighbors;
    private final List<Link> links = new ArrayList<>();
    private final List<Region> regions = new ArrayList<>();
    private final Map<Long, List<Station>> stationsBySystem = new HashMap<>();
    private final List<Place> places = new ArrayList<>();

    public StarMap(List<StarSystem> systems, List<Gate> gates, List<Station> stations) {
        this.systems = List.copyOf(systems);
        this.stations = List.copyOf(stations);
        xs = systems.stream().mapToDouble(system -> system.mapX() / METERS_BETWEEN_SYSTEMS).toArray();
        ys = systems.stream().mapToDouble(system -> -system.mapY() / METERS_BETWEEN_SYSTEMS).toArray();
        width = center(xs);
        height = center(ys);
        for (int i = 0; i < systems.size(); i++) {
            indexes.put(systems.get(i).id(), i);
            byName.put(systems.get(i).name().toLowerCase(Locale.ROOT), systems.get(i));
        }
        neighbors = connect(gates);
        stations.forEach(station -> stationsBySystem.computeIfAbsent(station.systemId(), id -> new ArrayList<>())
                .add(station));
        group();
    }

    private static double center(double[] values) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double value : values) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        if (values.length == 0) {
            return 0;
        }
        for (int i = 0; i < values.length; i++) {
            values[i] -= (min + max) / 2;
        }
        return max - min;
    }

    private int[][] connect(List<Gate> gates) {
        List<List<Integer>> connected = new ArrayList<>();
        systems.forEach(system -> connected.add(new ArrayList<>()));
        for (Gate gate : gates) {
            Integer from = indexes.get(gate.from());
            Integer to = indexes.get(gate.to());
            if (from == null || to == null || connected.get(from).contains(to)) {
                continue;
            }
            connected.get(from).add(to);
            connected.get(to).add(from);
            StarSystem a = systems.get(from);
            StarSystem b = systems.get(to);
            links.add(new Link(from, to, a.constellationId() == b.constellationId(),
                    a.regionId() == b.regionId()));
        }
        return connected.stream().map(list -> list.stream().mapToInt(Integer::intValue).sorted().toArray())
                .toArray(int[][]::new);
    }

    private void group() {
        Map<Long, List<Integer>> byRegion = new LinkedHashMap<>();
        Map<Long, StarSystem> constellations = new LinkedHashMap<>();
        for (int i = 0; i < systems.size(); i++) {
            StarSystem system = systems.get(i);
            byRegion.computeIfAbsent(system.regionId(), id -> new ArrayList<>()).add(i);
            constellations.putIfAbsent(system.constellationId(), system);
            places.add(new Place(Kind.SYSTEM, system.id(), system.name(),
                    system.securityText() + "  ·  " + system.region()));
        }
        byRegion.forEach((id, members) -> {
            String name = systems.get(members.getFirst()).region();
            regions.add(new Region(id, name, members.stream().mapToInt(Integer::intValue).toArray()));
            places.add(new Place(Kind.REGION, id, name, "Region"));
        });
        constellations.forEach((id, system) -> places.add(new Place(Kind.CONSTELLATION, id, system.constellation(),
                "Constellation  ·  " + system.region())));
        regions.sort(Comparator.comparingInt((Region region) -> region.systems().length).reversed()
                .thenComparing(Region::name));
    }

    public boolean isEmpty() {
        return systems.isEmpty();
    }

    public int size() {
        return systems.size();
    }

    public List<StarSystem> systems() {
        return systems;
    }

    public List<Station> stations() {
        return stations;
    }

    public StarSystem system(int index) {
        return systems.get(index);
    }

    public Optional<StarSystem> find(long systemId) {
        return Optional.ofNullable(indexes.get(systemId)).map(systems::get);
    }

    public Optional<StarSystem> find(String name) {
        return Optional.ofNullable(name).map(typed -> byName.get(typed.strip().toLowerCase(Locale.ROOT)));
    }

    public int indexOf(long systemId) {
        return indexes.getOrDefault(systemId, -1);
    }

    public double x(int index) {
        return xs[index];
    }

    public double y(int index) {
        return ys[index];
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    public int[] neighbors(int index) {
        return neighbors[index];
    }

    public boolean hasGate(int from, int to) {
        return IntStream.of(neighbors[from]).anyMatch(near -> near == to);
    }

    public List<Link> links() {
        return links;
    }

    public List<Region> regions() {
        return regions;
    }

    public List<Station> stationsIn(long systemId) {
        return stationsBySystem.getOrDefault(systemId, List.of());
    }

    public Optional<Station> station(long stationId) {
        return stations.stream().filter(station -> station.id() == stationId).findFirst();
    }

    public int[] systemsOf(Place place) {
        return IntStream.range(0, systems.size()).filter(i -> switch (place.kind()) {
            case SYSTEM -> systems.get(i).id() == place.id();
            case CONSTELLATION -> systems.get(i).constellationId() == place.id();
            case REGION -> systems.get(i).regionId() == place.id();
        }).toArray();
    }

    public List<Place> suggest(String text, int limit) {
        return matching(places, text, limit);
    }

    public List<Place> suggestSystems(String text, int limit) {
        return matching(places.stream().filter(place -> place.kind() == Kind.SYSTEM).toList(), text, limit);
    }

    private static List<Place> matching(List<Place> places, String text, int limit) {
        String wanted = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) {
            return List.of();
        }
        return places.stream()
                .filter(place -> place.name().toLowerCase(Locale.ROOT).contains(wanted))
                .sorted(Comparator.comparing((Place place) -> !place.name().toLowerCase(Locale.ROOT)
                                .startsWith(wanted))
                        .thenComparingInt(place -> place.name().length())
                        .thenComparing(Place::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Place::kind))
                .limit(limit)
                .toList();
    }
}
