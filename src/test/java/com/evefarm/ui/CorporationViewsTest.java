package com.evefarm.ui;

import com.evefarm.model.Corporation;
import com.evefarm.model.CorporationAccess;
import com.evefarm.model.ValueSummary;
import com.evefarm.model.ValueSummary.Item;
import com.evefarm.model.ValueSummary.Today;
import com.evefarm.service.CorporationService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CorporationViewsTest {

    private static final Corporation DCM = new Corporation(98_000_001L, "Deep Core Mining", "DCM");

    @Test
    void theCharactersListSaysWhatEachCanRead() {
        CorporationAccess director = new CorporationAccess(1, DCM.corporationId(), List.of("Director", "Trader"),
                Instant.EPOCH);
        CorporationAccess accountant = new CorporationAccess(2, DCM.corporationId(),
                List.of("Junior_Accountant", "Hangar_Take_1"), Instant.EPOCH);

        assertEquals("Not asked", CharactersDialog.corporationText(false, null, null));
        assertEquals("Run Update > Corporation", CharactersDialog.corporationText(true, null, null));
        assertEquals("Deep Core Mining [DCM]  ·  Director", CharactersDialog.corporationText(true, director, DCM));
        assertEquals("Deep Core Mining [DCM]  ·  Junior Accountant",
                CharactersDialog.corporationText(true, accountant, DCM));
        assertEquals("Corporation #98000001  ·  Contracts only", CharactersDialog.corporationText(
                true, new CorporationAccess(3, DCM.corporationId(), List.of(), Instant.EPOCH), null));
    }

    @Test
    void theGrandTotalCanAddTheCorporations() {
        Item rifter = new Item(587, "Rifter", 1);
        ValueSummary personal = new ValueSummary(Map.of("Wallet Balance", 40.0, "Assets", 50.0, "Implants", 10.0),
                new Today(5, 6, 7), rifter, rifter, null);
        ValueSummary mining = new ValueSummary(Map.of("Wallet Balance", 20.0, "Sell Orders", 10.0), null,
                new Item(23911, "Thanatos", 9), null, null);
        ValueSummary second = new ValueSummary(Map.of("Wallet Balance", 1.0), null, null, null, null);

        ValueSummary total = ValuesPanel.withCorporations(personal, List.of(
                new CorporationService.Card(DCM, mining), new CorporationService.Card(DCM, second)));

        assertEquals(Map.of("Wallet Balance", 61.0, "Assets", 50.0, "Implants", 10.0, "Sell Orders", 10.0),
                total.parts());
        assertEquals(131, total.total(), 1e-9);
        assertEquals(rifter, total.bestAsset(), "the items stay those of the characters");
        assertEquals(new Today(5, 6, 7), total.today());
        assertEquals(100, personal.total(), 1e-9, "and the characters' own values don't change");
    }
}
