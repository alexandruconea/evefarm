package com.evefarm.ui;

import com.evefarm.model.BlueprintChoice;
import com.evefarm.model.BlueprintRow;
import com.evefarm.service.BuildPlanner;
import com.evefarm.service.BuildRankingService.Ranked;
import com.evefarm.service.BuildRankingService.Source;
import com.evefarm.service.IndustryCalculator.Structure;
import com.evefarm.service.IndustryService;
import com.evefarm.service.StructureRigs;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhatToBuildTableModelTest {

    private static BlueprintRow blueprint(int quantity, int runs) {
        return new BlueprintRow(1, "Malpais Legate", 1, 691, "Rifter Blueprint", "", quantity, 10, 20, runs, "Jita",
                null, "Hangar", false);
    }

    private static Ranked ranked(BlueprintRow owned, Source source) {
        return new Ranked(new BlueprintChoice(691, "Rifter", "Frigate", "Ship", "Tech I"), owned, source, 10, 20, 587,
                "Rifter", 1, 400_000, 50_000, 100_000, Duration.ofHours(1), true, null);
    }

    @Test
    void theBlueprintColumnSaysWhichBlueprintTheNumbersCountWith() {
        assertEquals("Original", WhatToBuildTableModel.kind(ranked(blueprint(-1, -1), Source.OWNED)));
        assertEquals("Copy, 1 run", WhatToBuildTableModel.kind(ranked(blueprint(-2, 1), Source.OWNED)));
        assertEquals("Copy, 1,200 runs", WhatToBuildTableModel.kind(ranked(blueprint(-2, 1_200), Source.OWNED)));
        assertEquals("Researched original", WhatToBuildTableModel.kind(ranked(null, Source.RESEARCHED)));
        assertEquals("Invented", WhatToBuildTableModel.kind(ranked(null, Source.INVENTED)));
        assertEquals("Copy, price not counted", WhatToBuildTableModel.kind(ranked(null, Source.COPY)));
    }

    @Test
    void theMarginIsAPercentage() {
        assertEquals("14.6%", WhatToBuildTableModel.margin(0.146));
        assertEquals("", WhatToBuildTableModel.margin(null));
    }

    @Test
    void theSummarySaysWhatWasRankedAndWithWhichSettings() {
        IndustryService.Settings settings = new IndustryService.Settings(0, 1L, 1, 0, 0, false, "Ranni",
                Structure.RAITARU, List.of(StructureRigs.byId(37155).orElseThrow()), Structure.ATHANOR, List.of(), 0, null, BuildPlanner.Mode.ALL, 10, 20, Map.of(),
                BuildPlanner.Surplus.KEEP, IndustryService.Stock.NONE);

        String yours = WhatToBuildPanel.summary(692, false, settings, "Sabina Preda");
        String all = WhatToBuildPanel.summary(4_049, true, settings, "Sabina Preda");

        assertTrue(yours.startsWith("692 blueprints of yours and your corporations' ranked at "), yours);
        assertTrue(yours.contains("with the Calculator's settings: Sabina Preda, Raitaru in Ranni, 1 rig, "
                + "Build all from reactions."), yours);
        assertTrue(all.startsWith("4,049 blueprints in EVE ranked at "), all);
        assertTrue(WhatToBuildPanel.summary(0, false, settings, null).startsWith("None of your blueprints"));
    }
}
