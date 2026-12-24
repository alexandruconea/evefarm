package com.evefarm.ui;

import com.evefarm.model.StandingRow;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.ui.EveEntity.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StandingsTableModelTest {

    @Test
    void factionsAndCorporationsShowTheirLogo() {
        StandingRow faction = new StandingRow(1, "Pilot", 500001L, "faction", "Caldari State", 3.0, null, null, null,
                null, null, null, null);
        StandingRow corporation = new StandingRow(1, "Pilot", 1000035L, "npc_corp", "Caldari Navy", 4.1, null, null,
                500001L, "Caldari State", null, null, null);

        assertEquals(List.of(new EveEntity("Pilot", Kind.CHARACTER, 1L),
                        new EveEntity("Caldari State", Kind.FACTION, 500001L)),
                linked(StandingsTableModel.factionsAndCorporations(), faction));
        assertEquals(List.of(new EveEntity("Pilot", Kind.CHARACTER, 1L),
                        new EveEntity("Caldari Navy", Kind.CORPORATION, 1000035L),
                        new EveEntity("Caldari State", Kind.FACTION, 500001L)),
                linked(StandingsTableModel.factionsAndCorporations(), corporation));
    }

    @Test
    void anAgentShowsTheirPortraitAndTheLogosOfTheirCorporationAndFaction() {
        StandingRow agent = new StandingRow(1, "Pilot", 3008416L, "agent", "Antaken Kamola", 2.5, 1000035L,
                "Caldari Navy", 500001L, "Caldari State", 4, "Security", "Josameto");

        assertEquals(List.of(EveImage.portrait(1L), EveImage.portrait(3008416L), EveImage.logo(1000035L),
                        EveImage.logo(500001L)),
                linked(StandingsTableModel.agents(), agent).stream().map(EveEntity::image).toList());
    }

    private static List<EveEntity> linked(StandingsTableModel model, StandingRow row) {
        model.setRows(List.of(row));
        return IntStream.range(0, model.getColumnCount()).mapToObj(column -> model.getValueAt(0, column))
                .filter(EveEntity.class::isInstance).map(EveEntity.class::cast).filter(EveEntity::linked).toList();
    }
}
