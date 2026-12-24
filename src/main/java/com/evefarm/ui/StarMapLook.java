package com.evefarm.ui;

import com.evefarm.model.Incursion;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapList.Entry;
import com.evefarm.util.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.DoubleFunction;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

final class StarMapLook {

    private static final int RANKED = 50;
    private static final double SIDE_BY_SIDE = 2.5;
    private static final double VALUES_FROM = 46;
    private static final double NAMES_AS_VALUES_FROM = 95;
    private static final long CALDARI = 500_001L;
    private static final long MINMATAR = 500_002L;
    private static final long AMARR = 500_003L;
    private static final long GALLENTE = 500_004L;
    private static final Map<Long, Integer> EMPIRES = Map.of(CALDARI, StarMapColors.BLUE, MINMATAR,
            StarMapColors.RED, AMARR, StarMapColors.YELLOW, GALLENTE, StarMapColors.GREEN);
    private static final CompactIskNumberFormat COMPACT = new CompactIskNumberFormat();

    record LegendEntry(Color color, String text) {
    }

    record Scale(String from, List<Color> steps, String to) {
    }

    private final StarMap map;
    private final StarMapLayer layer;
    private final StarMapColors colors;
    private final Color[] fills;
    private final double[] weights;
    private final Color[] territories;
    private final String[] values;
    private final Map<Long, String> regionNotes = new HashMap<>();
    private final List<Entry> ranking = new ArrayList<>();
    private final List<LegendEntry> legend = new ArrayList<>();
    private Scale legendScale;

    private StarMapLook(StarMap map, StarMapLayer layer, StarMapColors colors) {
        this.map = map;
        this.layer = layer;
        this.colors = colors;
        fills = new Color[map.size()];
        weights = new double[map.size()];
        territories = new Color[map.size()];
        values = new String[map.size()];
        Arrays.fill(fills, colors.quiet());
    }

    static StarMapLook of(StarMapLayer layer, StarMap map, Live live, MyData mine, StarMapColors colors) {
        StarMapLook look = new StarMapLook(map, layer, colors);
        switch (layer) {
            case SECURITY -> look.showSecurity();
            case SOVEREIGNTY -> look.showHolders(live);
            case JUMPS -> look.showHeat(StarMapColors.BLUE, i -> live.jumps().getOrDefault(look.id(i), 0),
                    StarMapLook::count);
            case SHIP_KILLS -> look.showHeat(StarMapColors.RED, i -> {
                SystemKills kills = live.kills().getOrDefault(look.id(i), SystemKills.NONE);
                return kills.ships() + kills.pods();
            }, StarMapLook::count);
            case NPC_KILLS -> look.showHeat(StarMapColors.ORANGE,
                    i -> live.kills().getOrDefault(look.id(i), SystemKills.NONE).npcs(), StarMapLook::count);
            case INCURSIONS -> look.showIncursions(live);
            case WARFARE -> look.showWarfare(live);
            case MY_ASSETS -> look.showHeat(StarMapColors.AQUA, i -> mine.assets().getOrDefault(look.id(i), 0.0),
                    StarMapLook::isk);
            case MY_NPC_KILLS -> look.showHeat(StarMapColors.VIOLET,
                    i -> mine.npcKills().getOrDefault(look.id(i), 0), StarMapLook::count);
        }
        return look;
    }

    private long id(int index) {
        return map.system(index).id();
    }

    static String count(double value) {
        return Text.count(Math.round(value));
    }

    static String isk(double value) {
        return COMPACT.format(value) + " ISK";
    }

    static String percent(double share) {
        return String.format(Locale.US, "%.0f%%", share * 100);
    }

    private void showSecurity() {
        for (int i = 0; i < map.size(); i++) {
            StarSystem system = map.system(i);
            fills[i] = colors.security(system.security());
            weights[i] = 0.4;
            values[i] = system.securityText();
        }
        legendScale = new Scale("0.0", IntStream.rangeClosed(0, 10).mapToObj(level -> colors.security(level / 10.0))
                .toList(), "1.0");
        map.regions().stream().sorted(Comparator.comparing(StarMap.Region::name)).forEach(region ->
                ranking.add(new Entry(colors.security(IntStream.of(region.systems())
                        .mapToDouble(i -> map.system(i).security()).average().orElse(0)), region.name(), "",
                        systems(region.systems().length), region.systems())));
    }

    private void showHeat(int hue, IntToDoubleFunction amounts, DoubleFunction<String> text) {
        double[] amount = IntStream.range(0, map.size()).mapToDouble(amounts).toArray();
        double most = Arrays.stream(amount).max().orElse(0);
        for (int i = 0; i < amount.length; i++) {
            if (amount[i] > 0) {
                weights[i] = share(amount[i], most);
                fills[i] = colors.heat(hue, weights[i]);
                values[i] = text.apply(amount[i]);
            }
        }
        if (most <= 0) {
            return;
        }
        for (StarMap.Region region : map.regions()) {
            double sum = IntStream.of(region.systems()).mapToDouble(i -> amount[i]).sum();
            if (sum > 0) {
                regionNotes.put(region.id(), text.apply(sum));
            }
        }
        IntStream.range(0, amount.length).filter(i -> amount[i] > 0).boxed()
                .sorted(Comparator.comparingDouble((Integer i) -> amount[i]).reversed()).limit(RANKED)
                .forEach(i -> ranking.add(new Entry(fills[i], map.system(i).name(), map.system(i).region(),
                        values[i], i)));
        List<Color> steps = new ArrayList<>(List.of(colors.quiet()));
        IntStream.rangeClosed(0, 6).forEach(step -> steps.add(colors.heat(hue, step / 6.0)));
        legendScale = new Scale("0", steps, text.apply(most));
    }

    static double share(double amount, double most) {
        return amount <= 0 ? 0 : 0.1 + 0.9 * Math.pow(Math.log1p(amount) / Math.log1p(most), 1.7);
    }

    private void showHolders(Live live) {
        Map<Long, List<Integer>> held = new HashMap<>();
        for (int i = 0; i < map.size(); i++) {
            SystemHolder holder = live.holders().get(id(i));
            if (holder != null) {
                held.computeIfAbsent(holder.ownerId(), owner -> new ArrayList<>()).add(i);
            }
        }
        Map<Long, Color> ownerColors = ownerColors(live, held);
        held.forEach((owner, systems) -> systems.forEach(i -> {
            fills[i] = ownerColors.get(owner);
            territories[i] = colors.faded(fills[i], colors.dark() ? 0.26 : 0.2);
            weights[i] = 0.4;
            values[i] = live.name(owner);
        }));
        for (StarMap.Region region : map.regions()) {
            Map<Long, Integer> shares = new HashMap<>();
            for (int i : region.systems()) {
                SystemHolder holder = live.holders().get(id(i));
                if (holder != null) {
                    shares.merge(holder.ownerId(), 1, Integer::sum);
                }
            }
            shares.entrySet().stream().max(Map.Entry.<Long, Integer>comparingByValue()
                            .thenComparing(Map.Entry.comparingByKey()))
                    .ifPresent(most -> regionNotes.put(region.id(), live.name(most.getKey())));
        }
        held.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<Long, List<Integer>> entry) -> entry.getValue().size())
                        .reversed().thenComparing(entry -> live.name(entry.getKey())))
                .forEach(entry -> ranking.add(new Entry(ownerColors.get(entry.getKey()), live.name(entry.getKey()),
                        "", systems(entry.getValue().size()), indexes(entry.getValue()))));
    }

    private Map<Long, Color> ownerColors(Live live, Map<Long, List<Integer>> held) {
        Map<Long, Map<Long, Integer>> closeness = closeness(live);
        Map<Long, Integer> hues = new HashMap<>(EMPIRES);
        for (long owner : new TreeMap<>(held).keySet()) {
            if (hues.containsKey(owner)) {
                continue;
            }
            int[] clashes = new int[StarMapColors.HUES];
            closeness.getOrDefault(owner, Map.of()).forEach((other, close) -> {
                if (hues.containsKey(other)) {
                    clashes[hues.get(other)] += close;
                }
            });
            int preferred = Math.floorMod(Long.hashCode(owner * 31), StarMapColors.HUES);
            hues.put(owner, IntStream.range(0, StarMapColors.HUES)
                    .map(step -> (preferred + step) % StarMapColors.HUES).boxed()
                    .min(Comparator.comparingInt(hue -> clashes[hue])).orElse(preferred));
        }
        Map<Long, Color> result = new HashMap<>();
        held.keySet().forEach(owner -> result.put(owner, colors.hue(hues.get(owner))));
        return result;
    }

    private Map<Long, Map<Long, Integer>> closeness(Live live) {
        Integer[] byX = IntStream.range(0, map.size()).filter(i -> live.holders().containsKey(id(i))).boxed()
                .sorted(Comparator.comparingDouble(map::x)).toArray(Integer[]::new);
        Map<Long, Map<Long, Integer>> closeness = new HashMap<>();
        for (int first = 0; first < byX.length; first++) {
            int a = byX[first];
            long owner = live.holders().get(id(a)).ownerId();
            for (int second = first + 1; second < byX.length; second++) {
                int b = byX[second];
                if (map.x(b) - map.x(a) > SIDE_BY_SIDE) {
                    break;
                }
                long other = live.holders().get(id(b)).ownerId();
                if (owner != other && Math.abs(map.y(b) - map.y(a)) <= SIDE_BY_SIDE) {
                    closeness.computeIfAbsent(owner, id -> new HashMap<>()).merge(other, 1, Integer::sum);
                    closeness.computeIfAbsent(other, id -> new HashMap<>()).merge(owner, 1, Integer::sum);
                }
            }
        }
        return closeness;
    }

    private void showIncursions(Live live) {
        Color color = colors.hue(StarMapColors.RED);
        for (Incursion incursion : live.incursions()) {
            int[] systems = incursion.systemIds().stream().mapToInt(map::indexOf).filter(i -> i >= 0).toArray();
            if (systems.length == 0) {
                continue;
            }
            for (int i : systems) {
                boolean staging = id(i) == incursion.stagingSystemId();
                fills[i] = color;
                territories[i] = colors.faded(color, 0.3);
                weights[i] = staging ? 1 : 0.6;
                values[i] = staging ? "Staging" : percent(incursion.influence());
            }
            StarSystem first = map.system(systems[0]);
            regionNotes.put(first.regionId(), "Incursion");
            ranking.add(new Entry(color, first.constellation(), first.region() + "  ·  "
                    + Text.titleCase(incursion.state()) + (incursion.boss() ? ", boss seen" : ""),
                    percent(incursion.influence()), systems));
        }
        if (!ranking.isEmpty()) {
            legend.add(new LegendEntry(color, "Under incursion"));
        }
    }

    private void showWarfare(Live live) {
        Map<Long, Color> occupiers = new LinkedHashMap<>();
        for (int i = 0; i < map.size(); i++) {
            WarfareSystem system = live.warfare().get(id(i));
            if (system == null) {
                continue;
            }
            Color color = EMPIRES.containsKey(system.occupierId()) ? colors.hue(EMPIRES.get(system.occupierId()))
                    : colors.hue(StarMapColors.VIOLET);
            occupiers.putIfAbsent(system.occupierId(), color);
            fills[i] = color;
            territories[i] = colors.faded(color, 0.26);
            weights[i] = 0.3 + 0.7 * system.contested();
            values[i] = percent(system.contested());
        }
        occupiers.forEach((id, color) -> legend.add(new LegendEntry(color, live.name(id))));
        IntStream.range(0, map.size()).filter(i -> live.warfare().containsKey(id(i))).boxed()
                .sorted(Comparator.comparingDouble((Integer i) -> live.warfare().get(id(i)).contested()).reversed())
                .limit(RANKED)
                .forEach(i -> ranking.add(new Entry(fills[i], map.system(i).name(),
                        live.name(live.warfare().get(id(i)).occupierId()), values[i], i)));
    }

    private static int[] indexes(List<Integer> systems) {
        return systems.stream().mapToInt(Integer::intValue).toArray();
    }

    static String systems(int count) {
        return count == 1 ? "1 system" : count(count) + " systems";
    }

    StarMapColors colors() {
        return colors;
    }

    Color fill(int index) {
        return fills[index];
    }

    double weight(int index) {
        return weights[index];
    }

    Color territory(int index) {
        return territories[index];
    }

    String value(int index) {
        return values[index];
    }

    double valuesFrom() {
        return layer == StarMapLayer.SOVEREIGNTY ? NAMES_AS_VALUES_FROM : VALUES_FROM;
    }

    String regionNote(long regionId) {
        return regionNotes.get(regionId);
    }

    String rankingTitle() {
        return ranking.isEmpty() ? "Nothing to show yet" : layer.rankingTitle();
    }

    List<Entry> ranking() {
        return ranking;
    }

    List<LegendEntry> legend() {
        return legend;
    }

    Scale legendScale() {
        return legendScale;
    }
}
