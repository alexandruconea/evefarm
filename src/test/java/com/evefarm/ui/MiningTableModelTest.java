package com.evefarm.ui;

import com.evefarm.model.RefinedMaterial;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MiningTableModelTest {

    @Test
    void whatAnOreRefinesIntoIsReadOneMaterialPerLine() {
        assertEquals("Tritanium: 12,000 = 48,000.00 ISK\nMorphite: 3 (no price)",
                MiningTableModel.refinedIntoToolTip(List.of(new RefinedMaterial("Tritanium", 12_000.4, 120, 48_000.0),
                        new RefinedMaterial("Morphite", 3, 0.03, null))));
        assertNull(MiningTableModel.refinedIntoToolTip(List.of()));
    }
}
