package com.evefarm.ui;

import com.evefarm.model.StructureRig;
import com.evefarm.service.IndustryCalculator.Security;
import com.evefarm.service.StructureRigs;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StructureRigsDialogTest {

    private static StructureRig rig(int typeId) {
        return StructureRigs.byId(typeId).orElseThrow();
    }

    @Test
    void eachRigSaysWhatItTakesOffWhereYouBuildAndForWhat() {
        assertEquals("-5.04% materials in null-sec for Frigate, Shuttle, Destroyer",
                StructureRigsDialog.effect(rig(37155), Security.NULL));
        assertEquals("-2.4% materials and -24% time in high-sec for Frigate, Shuttle, Destroyer",
                StructureRigsDialog.effect(rig(43715), Security.HIGH));
        assertEquals("No bonus in high-sec. Covers Intermediate Materials, Composite, Unrefined Mineral",
                StructureRigsDialog.effect(rig(46487), Security.HIGH));
    }

    @Test
    void theButtonSaysHowManyRigsCountForTheItem() {
        assertEquals("None fitted", StructureRigsDialog.summary(0, List.of()));
        assertEquals("2 fitted", StructureRigsDialog.summary(2, null));
        assertEquals("3 fitted, 2 used", StructureRigsDialog.summary(3, List.of(rig(37155), rig(37162))));
        assertEquals("1 fitted, none used", StructureRigsDialog.summary(1, List.of()));
    }
}
