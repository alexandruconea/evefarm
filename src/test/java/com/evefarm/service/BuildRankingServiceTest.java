package com.evefarm.service;

import com.evefarm.model.BlueprintChoice;
import com.evefarm.model.BlueprintRow;
import com.evefarm.model.TechLevel;
import com.evefarm.service.BuildRankingService.Ranked;
import com.evefarm.service.BuildRankingService.Source;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BuildRankingServiceTest {

    private static final int RIFTER_BLUEPRINT = 691;
    private static final int FUEL_BLOCK_BLUEPRINT = 4313;
    private static final int REACTION_FORMULA = 46166;

    private static BlueprintRow blueprint(String owner, int typeId, int quantity, int me, int te, int runs) {
        return new BlueprintRow(1, owner, typeId * 10L + me, typeId, "Blueprint " + typeId, "", quantity, me, te,
                runs, "Jita", null, "Hangar", false);
    }

    private static Ranked ranked(int productId, double iskPerHour, boolean canBuild, String category,
                                 String metaGroup) {
        return new Ranked(new BlueprintChoice(productId * 10, "Item " + productId, "Group", category, metaGroup),
                null, Source.RESEARCHED, 10, 20, productId, "Item " + productId, 1, 1_000_000, 100_000, iskPerHour,
                Duration.ofHours(1), canBuild, null);
    }

    @Test
    void eachBlueprintTypeIsRankedOnceWithTheBestOneYouHave() {
        BlueprintRow copy = blueprint("Malpais Legate", RIFTER_BLUEPRINT, -2, 8, 16, 10);
        BlueprintRow original = blueprint("Isolated Tech [ISOTE]", RIFTER_BLUEPRINT, -1, 10, 20, -1);
        BlueprintRow fuel = blueprint("Sabina Preda", FUEL_BLOCK_BLUEPRINT, -1, 10, 20, -1);
        BlueprintRow formula = blueprint("Sabina Preda", REACTION_FORMULA, -1, 0, 0, -1);

        List<BlueprintRow> best = BuildRankingService.bestOfEachType(List.of(copy, fuel, original, formula),
                Set.of(RIFTER_BLUEPRINT, FUEL_BLOCK_BLUEPRINT));

        assertEquals(List.of(original, fuel), best, "a reaction formula isn't built in the Calculator");
    }

    @Test
    void whatYourCharacterCanBuildComesFirstThenTheMostIskPerHour() {
        List<Ranked> ordered = BuildRankingService.ordered(List.of(ranked(1, 5_000_000, true, "Ship", "Tech I"),
                ranked(2, 50_000_000, false, "Ship", "Tech I"), ranked(3, 9_000_000, true, "Ship", "Tech I")));

        assertEquals(List.of(3, 1, 2), ordered.stream().map(Ranked::productId).toList());
    }

    @Test
    void theRankingIsFilteredByTechLevelAndCategory() {
        List<Ranked> ranked = List.of(ranked(1, 1, true, "Ship", "Tech I"), ranked(2, 1, true, "Ship", "Tech II"),
                ranked(3, 1, true, "Charge", "Tech I"), ranked(4, 1, true, "Module", "Faction"),
                ranked(5, 1, true, "Module", null));

        assertEquals(List.of(1, 3, 5), ids(BuildRankingService.filtered(ranked, EnumSet.of(TechLevel.TECH_I), null)),
                "an item without a meta group counts as T1");
        assertEquals(List.of(1, 2), ids(BuildRankingService.filtered(ranked,
                EnumSet.of(TechLevel.TECH_I, TechLevel.TECH_II), "Ship")));
        assertEquals(List.of(4), ids(BuildRankingService.filtered(ranked, EnumSet.of(TechLevel.FACTION), "Module")));
        assertEquals(List.of("Charge", "Module", "Ship"), BuildRankingService.categories(ranked));
    }

    @Test
    void theMarginIsTheProfitOverTheCost() {
        assertEquals(0.1, ranked(1, 1, true, "Ship", "Tech I").margin(), 1e-12);
        assertNull(new Ranked(new BlueprintChoice(1, "Item", "Group", null, null), null, Source.COPY, 0, 0, 1, "Item",
                1, 0, 0, 0, Duration.ZERO, true, null).margin());
    }

    @Test
    void metaGroupsAreSortedIntoTheTechLevelsYouChooseFrom() {
        assertEquals(TechLevel.TECH_I, TechLevel.of("Structure Tech I"));
        assertEquals(TechLevel.TECH_II, TechLevel.of("Tech II"));
        assertEquals(TechLevel.TECH_III, TechLevel.of("Tech III"));
        assertEquals(TechLevel.FACTION, TechLevel.of("Structure Faction"));
        assertEquals(TechLevel.STORYLINE, TechLevel.of("Storyline"));
        assertEquals(TechLevel.OTHER, TechLevel.of("Officer"));
        assertEquals(TechLevel.TECH_I, TechLevel.of(null));
    }

    private static List<Integer> ids(List<Ranked> ranked) {
        return ranked.stream().map(Ranked::productId).toList();
    }
}
