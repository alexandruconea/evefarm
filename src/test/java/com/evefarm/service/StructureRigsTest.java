package com.evefarm.service;

import com.evefarm.model.ItemKind;
import com.evefarm.model.StructureRig;
import com.evefarm.service.IndustryCalculator.Structure;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructureRigsTest {

    private static StructureRig rig(int typeId) {
        return StructureRigs.byId(typeId).orElseThrow();
    }

    @Test
    void everyManufacturingAndReactorRigFitsItsStructure() throws IOException {
        try (InputStream rigs = StructureRigs.class.getResourceAsStream("/industry/structure-rigs.json")) {
            assertEquals(50 + 28 + 7 + 12 + 2, new ObjectMapper().readTree(rigs).size());
        }
        assertEquals(50, StructureRigs.fitting(Structure.RAITARU).size());
        assertEquals(28, StructureRigs.fitting(Structure.AZBEL).size());
        assertEquals(7, StructureRigs.fitting(Structure.SOTIYO).size());
        assertEquals(12, StructureRigs.fitting(Structure.ATHANOR).size());
        assertEquals(2, StructureRigs.fitting(Structure.TATARA).size());
        assertEquals(List.of(), StructureRigs.fitting(Structure.NPC_STATION));
        assertEquals("Advanced Component ME I", StructureRigs.fitting(Structure.RAITARU).getFirst().label());
    }

    @Test
    void rigsHaveShortNamesLikeInTheGame() {
        assertEquals("Basic Small Ship ME II", rig(37155).label());
        assertEquals("Advanced Medium Ship Efficiency I", rig(43709).label());
        assertEquals("Equipment and Consumable Efficiency II", rig(37179).label());
        assertEquals("Composite Reactor TE I", rig(46484).label());
        assertEquals("Thukker Basic Capital Component ME", rig(45544).label());
    }

    @Test
    void aRigCoversItsGroupsAndCategories() {
        StructureRig advancedMediumShips = rig(43859);
        StructureRig structures = rig(43875);

        assertTrue(advancedMediumShips.affects(new ItemKind(358, 6)), "Heavy Assault Cruisers");
        assertTrue(advancedMediumShips.affects(new ItemKind(957, 32)), "every subsystem");
        assertFalse(advancedMediumShips.affects(new ItemKind(26, 6)), "Tech I cruisers have their own rig");
        assertTrue(structures.affects(new ItemKind(1136, 4)), "fuel blocks");
        assertFalse(structures.affects(null));
        assertFalse(structures.affects(ItemKind.UNKNOWN));
    }

    @Test
    void savedRigsComeBackOnlyWhereTheyFit() {
        List<StructureRig> rigs = StructureRigs.parse("37155, 43715,x,,46487,37162", Structure.RAITARU);

        assertEquals(List.of(37155, 37162), rigs.stream().map(StructureRig::typeId).toList());
        assertEquals("37155,37162", StructureRigs.format(rigs));
        assertEquals(List.of(), StructureRigs.parse(null, Structure.AZBEL));
        assertEquals(List.of(), StructureRigs.parse("37155", Structure.NPC_STATION));
    }
}
