package com.evefarm.ui;

import com.evefarm.service.BuildPlanner;
import com.evefarm.ui.ChainTableModel.Input;
import com.evefarm.ui.ChainTableModel.Job;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChainTableModelTest {

    private static final int OXYGEN_FUEL_BLOCK = 4312;
    private static final int TITANIUM_CHROMIDE = 16654;

    private static Job fuelBlocks(String step) {
        return new Job(step, OXYGEN_FUEL_BLOCK, "Oxygen Fuel Block", "Manufacturing", 2, 80, 70, 0, 10,
                Duration.ofMinutes(14), List.of(new Input(44, "Enriched Uranium", 8, "Bought"),
                new Input(3683, "Oxygen", 40, "Bought")));
    }

    private static Job chromide() {
        return new Job("Step 3 · 9h 36m", TITANIUM_CHROMIDE, "Titanium Chromide", "Reaction", 4, 800, 700, 0, 100,
                Duration.ofHours(9), List.of(new Input(OXYGEN_FUEL_BLOCK, "Oxygen Fuel Block", 20, "Step 2")));
    }

    private static List<String> items(ChainTableModel model) {
        return model.rows().stream().map(line -> (String) model.getValueAt(model.rows().indexOf(line), 1)).toList();
    }

    @Test
    void aJobShowsWhatItUsesRightUnderItWhenOpened() {
        ChainTableModel model = new ChainTableModel();
        Job fuel = fuelBlocks("Step 2 · 11h 33m");
        model.setJobs(List.of(fuel, chromide()));

        assertEquals(List.of("Oxygen Fuel Block", "Titanium Chromide"), items(model));

        model.setExpanded(fuel, true);

        assertEquals(List.of("Oxygen Fuel Block", "Enriched Uranium", "Oxygen", "Titanium Chromide"), items(model));
        assertEquals("", model.getValueAt(1, 0), "what a job uses has no step of its own");
        assertEquals("Bought", model.getValueAt(1, 2));
        assertEquals("", model.getValueAt(1, 3), "nor runs");
        assertEquals("8", model.getValueAt(1, 5), "Needed holds how many the job uses");

        model.setExpanded(fuel, false);

        assertEquals(List.of("Oxygen Fuel Block", "Titanium Chromide"), items(model));
    }

    @Test
    void anOpenJobStaysOpenWhenTheChainIsWorkedOutAgain() {
        ChainTableModel model = new ChainTableModel();
        model.setJobs(List.of(fuelBlocks("Step 2 · 11h 33m"), chromide()));
        model.setExpanded(model.rowAt(0).job(), true);

        model.setJobs(List.of(fuelBlocks("Step 2 · 23h 06m"), chromide()));

        assertTrue(model.isExpanded(model.rowAt(0).job()));
        assertEquals(4, model.getRowCount());
        assertEquals(3, model.rowOf(model.rowAt(3).job()));
    }

    @Test
    void everyJobOpensAndClosesAtOnce() {
        ChainTableModel model = new ChainTableModel();
        model.setJobs(List.of(fuelBlocks("Step 2 · 11h 33m"), chromide()));

        model.setAllExpanded(true);

        assertEquals(List.of("Oxygen Fuel Block", "Enriched Uranium", "Oxygen", "Titanium Chromide",
                "Oxygen Fuel Block"), items(model));
        assertEquals("Step 2", model.getValueAt(4, 2), "the fuel block comes from step 2");

        model.setAllExpanded(false);

        assertEquals(2, model.getRowCount());
    }

    @Test
    void whatAJobUsesComesFromAStepTheShoppingListOrYourStock() {
        BuildPlanner.Purchase toBuy = new BuildPlanner.Purchase(34, 400, 100, 4.0);
        BuildPlanner.Purchase stocked = new BuildPlanner.Purchase(34, 400, 400, 4.0);
        BuildPlanner.Component fromStock = new BuildPlanner.Component(OXYGEN_FUEL_BLOCK, false, 20, 20, 0, 0, 0, 0,
                true, Duration.ZERO, 0, List.of(), 0);

        assertEquals("Step 2", ChainTableModel.source(2, null, null));
        assertEquals("Bought", ChainTableModel.source(null, toBuy, null));
        assertEquals("In stock", ChainTableModel.source(null, stocked, null));
        assertEquals("In stock", ChainTableModel.source(null, null, fromStock),
                "a component you have enough of needs no job");
        assertEquals("Bought", ChainTableModel.source(null, null, null));
    }
}
