package com.evefarm.ui;

import com.evefarm.model.Incursion;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapFacts.Fact;
import com.evefarm.ui.StarMapList.Entry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.GENESIS;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.NIYABAINEN;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.THE_FORGE;
import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapLookTest {

    private static final long MINERS = 1L;
    private static final long PIRATES = 2L;
    private static final long CALDARI = 500_001L;
    private static final long GALLENTE = 500_004L;
    private static final Map<Long, String> NAMES = Map.of(MINERS, "Miners United", PIRATES, "Pirates", CALDARI,
            "Caldari State", GALLENTE, "Gallente Federation");

    private final StarMap map = StarMapFixture.newEden();
    private final StarMapColors colors = StarMapColors.ofTheme();

    private static Live live(Map<Long, SystemKills> kills, Map<Long, Integer> jumps, Map<Long, SystemHolder> holders,
                             List<Incursion> incursions, Map<Long, WarfareSystem> warfare) {
        return new Live(kills, jumps, holders, incursions, warfare, NAMES, Instant.EPOCH, List.of());
    }

    private static Live held(Map<Long, SystemHolder> holders) {
        return live(Map.of(), Map.of(), holders, List.of(), Map.of());
    }

    private static SystemHolder by(long owner) {
        return new SystemHolder(owner, null, null, null);
    }

    private StarMapLook look(StarMapLayer layer, Live live) {
        return StarMapLook.of(layer, map, live, MyData.NONE, colors);
    }

    private static List<String> names(StarMapLook look) {
        return look.ranking().stream().map(Entry::name).toList();
    }

    @Test
    void theBusiestSystemsStandOutAndComeFirst() {
        StarMapLook look = look(StarMapLayer.JUMPS, live(Map.of(), Map.of(PERIMETER, 500, JITA, 2_000, AMARR, 1_000),
                Map.of(), List.of(), Map.of()));
        int jita = map.indexOf(JITA);
        int amarr = map.indexOf(AMARR);
        int perimeter = map.indexOf(PERIMETER);
        int ahbazon = map.indexOf(AHBAZON);

        assertEquals("The busiest systems", look.rankingTitle());
        assertEquals(List.of("Jita", "Amarr", "Perimeter"), names(look));
        assertEquals("2,000", look.ranking().getFirst().value());
        assertEquals(1, look.weight(jita), 1e-9);
        assertTrue(look.weight(amarr) < 1 && look.weight(amarr) > look.weight(perimeter));
        assertTrue(look.weight(perimeter) > look.weight(ahbazon));
        assertEquals(colors.quiet(), look.fill(ahbazon));
        assertNull(look.value(ahbazon));
        assertEquals("2,500", look.regionNote(THE_FORGE));
        assertNull(look.regionNote(GENESIS));
        assertEquals("2,000", look.legendScale().to());
    }

    @Test
    void shipsAndPodsAreCountedTogether() {
        StarMapLook look = look(StarMapLayer.SHIP_KILLS, live(Map.of(AHBAZON, new SystemKills(4, 3, 900)), Map.of(),
                Map.of(), List.of(), Map.of()));

        assertEquals("7", look.value(map.indexOf(AHBAZON)));
    }

    @Test
    void whatYouOwnIsShownInIsk() {
        StarMapLook look = StarMapLook.of(StarMapLayer.MY_ASSETS, map, Live.NONE,
                new MyData(Map.of(JITA, 12.4e9, AMARR, 3.1e9), Map.of(), Map.of()), colors);

        assertEquals(List.of("12.4B ISK", "3.1B ISK"), look.ranking().stream().map(Entry::value).toList());
    }

    @ParameterizedTest
    @EnumSource(value = StarMapLayer.class, names = "SECURITY", mode = EnumSource.Mode.EXCLUDE)
    void beforeAnythingIsReadThereIsNothingToRank(StarMapLayer layer) {
        StarMapLook look = look(layer, Live.NONE);

        assertEquals("Nothing to show yet", look.rankingTitle());
        assertEquals(List.of(), look.ranking());
        assertNull(look.legendScale());
        assertEquals(List.of(), look.legend());
    }

    @Test
    void securityListsTheRegionsByName() {
        StarMapLook look = look(StarMapLayer.SECURITY, Live.NONE);

        assertEquals(List.of("Delve", "Domain", "Genesis", "The Forge"), names(look));
        assertEquals("1 system", look.ranking().getFirst().value());
        assertEquals("4 systems", look.ranking().getLast().value());
        assertEquals("-0.4", look.value(map.indexOf(HOME_IN_DELVE)));
        assertNotEquals(look.fill(map.indexOf(JITA)), look.fill(map.indexOf(HOME_IN_DELVE)));
    }

    @Test
    void theHolderOfMostSystemsComesFirstAndIsWrittenUnderTheRegion() {
        StarMapLook look = look(StarMapLayer.SOVEREIGNTY, held(Map.of(JITA, by(MINERS), PERIMETER, by(MINERS),
                NIYABAINEN, by(PIRATES))));

        assertEquals(List.of("Miners United", "Pirates"), names(look));
        assertEquals(List.of("2 systems", "1 system"), look.ranking().stream().map(Entry::value).toList());
        assertEquals("Miners United", look.regionNote(THE_FORGE));
        assertEquals("Pirates", look.value(map.indexOf(NIYABAINEN)));
        assertEquals(look.fill(map.indexOf(JITA)), look.fill(map.indexOf(PERIMETER)));
        assertNull(look.territory(map.indexOf(AMARR)));
    }

    @Test
    void holdersSideBySideNeverShareAColor() {
        StarMap row = new StarMap(IntStream.range(0, 60).mapToObj(i -> system(i + 1, "System " + i, -0.5, "A", "A",
                i % 20, i / 20 * 5)).toList(), List.of(), List.of());
        Map<Long, SystemHolder> holders = new HashMap<>();
        row.systems().forEach(system -> holders.put(system.id(), by(99_000_000L + system.id() * 8)));

        StarMapLook look = StarMapLook.of(StarMapLayer.SOVEREIGNTY, row, held(holders), MyData.NONE, colors);

        for (int i = 0; i + 1 < row.size(); i++) {
            if (row.y(i) == row.y(i + 1)) {
                assertNotEquals(look.fill(i), look.fill(i + 1), "systems " + i + " and " + (i + 1));
            }
        }
    }

    @Test
    void anIncursionShowsWhereItStages() {
        StarMapLook look = look(StarMapLayer.INCURSIONS, live(Map.of(), Map.of(), Map.of(), List.of(
                new Incursion("established", 0.25, true, JITA, List.of(JITA, PERIMETER, 1L)),
                new Incursion("mobilizing", 0.5, false, 1, List.of(1L))), Map.of()));

        Entry entry = look.ranking().getFirst();
        assertEquals(1, look.ranking().size());
        assertEquals("Kimotoro", entry.name());
        assertEquals("The Forge  ·  Established, boss seen", entry.detail());
        assertEquals("25%", entry.value());
        assertEquals("Staging", look.value(map.indexOf(JITA)));
        assertEquals("25%", look.value(map.indexOf(PERIMETER)));
        assertEquals("Incursion", look.regionNote(THE_FORGE));
    }

    @Test
    void factionWarfareComesWithTheMostContestedSystemFirst() {
        StarMapLook look = look(StarMapLayer.WARFARE, live(Map.of(), Map.of(), Map.of(), List.of(),
                Map.of(AHBAZON, new WarfareSystem(CALDARI, 0.2), ASHAB, new WarfareSystem(GALLENTE, 0.75))));

        assertEquals(List.of("Ashab", "Ahbazon"), names(look));
        assertEquals("75%", look.ranking().getFirst().value());
        assertEquals("Gallente Federation", look.ranking().getFirst().detail());
        assertEquals(2, look.legend().size());
    }

    @Test
    void aSystemListsOnlyWhatIsKnownAboutIt() {
        int jita = map.indexOf(JITA);
        assertEquals(List.of(), StarMapFacts.of(map, jita, Live.NONE, MyData.NONE, List.of()));

        Live live = live(Map.of(JITA, new SystemKills(17, 7, 62)), Map.of(JITA, 2_547),
                Map.of(JITA, new SystemHolder(MINERS, 6.0, Instant.parse("2026-12-24T09:30:00Z"),
                        Instant.parse("2026-12-24T12:30:00Z"))),
                List.of(new Incursion("established", 0.25, true, JITA, List.of(JITA))),
                Map.of(JITA, new WarfareSystem(CALDARI, 0.4)));

        assertEquals(List.of(new Fact("Here now", "Trader, Scout"), new Fact("Held by", "Miners United"),
                new Fact("Defense multiplier", "6.0"), new Fact("Vulnerable", "09:30 – 12:30 EVE"),
                new Fact("Jumps (1 h)", "2,547"), new Fact("Ships lost (1 h)", "17"),
                new Fact("Pods lost (1 h)", "7"), new Fact("NPCs killed (1 h)", "62"),
                new Fact("Occupied by", "Caldari State"), new Fact("Contested", "40%"),
                new Fact("Incursion", "Established, 25%, staging system"), new Fact("Your assets", "12.4B ISK"),
                new Fact("Your NPC kills", "1,200")),
                StarMapFacts.of(map, jita, live, new MyData(Map.of(JITA, 12.4e9), Map.of(), Map.of(JITA, 1_200)),
                        List.of("Trader", "Scout")));
    }

    @Test
    void everySystemHasAColorAndTheTopOfTheRankingLeadsThere() {
        for (StarMapLayer layer : StarMapLayer.values()) {
            StarMapLook look = look(layer, held(Map.of(JITA, by(MINERS))));
            assertTrue(IntStream.range(0, map.size()).allMatch(i -> look.fill(i) != null), layer::toString);
        }
        Entry holder = look(StarMapLayer.SOVEREIGNTY, held(Map.of(JITA, by(MINERS)))).ranking().getFirst();
        assertEquals("Jita", IntStream.of(holder.systems()).mapToObj(map::system).map(StarSystem::name).findFirst()
                .orElseThrow());
    }
}
