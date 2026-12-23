package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenamesTest {

    @Test
    void theNamesFromWhenTheWindowOpenedLeadToTheOnesItIsSavedWith() {
        Renames renames = new Renames(List.of("Miners", "Traders", "Haulers", "Scouts"));

        renames.rename("Miners", "Tmp");
        renames.rename("Traders", "Miners");
        renames.rename("Tmp", "Traders");
        renames.remove("Haulers");
        renames.rename("New Group", "Haulers");
        renames.rename("Scouts", "Eyes");
        renames.rename("Eyes", "Scouts");

        assertEquals(Map.of("Miners", "Traders", "Traders", "Miners"), renames.all());
    }

    @Test
    void aGroupThatTakesTheNameOfADeletedOneKeepsItsViews() {
        Renames renames = new Renames(List.of("Alts", "Old Alts"));

        renames.remove("Old Alts");
        renames.rename("Alts", "Old Alts");

        assertEquals(Map.of("Alts", "Old Alts"), renames.all());
    }
}
