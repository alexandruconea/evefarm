package com.evefarm.ui;

import com.evefarm.model.CharacterRole;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CharactersDialogTest {

    private static final long MALPAIS = 1L;
    private static final long SABINA = 2L;
    private static final long VARLAX = 3L;

    @Test
    void theListSaysWhatEachCharacterIsUsedFor() {
        Map<CharacterRole, Long> roles = new EnumMap<>(CharacterRole.class);
        roles.put(CharacterRole.INDUSTRY, SABINA);
        roles.put(CharacterRole.SELLING, VARLAX);

        assertEquals("Main", CharactersDialog.usedFor(MALPAIS, MALPAIS, roles));
        assertEquals("Industry", CharactersDialog.usedFor(SABINA, MALPAIS, roles));
        assertEquals("Selling", CharactersDialog.usedFor(VARLAX, MALPAIS, roles));
    }

    @Test
    void theMainDoesEverythingNobodyElseWasChosenFor() {
        Map<CharacterRole, Long> roles = new EnumMap<>(CharacterRole.class);
        roles.put(CharacterRole.INDUSTRY, MALPAIS);
        roles.put(CharacterRole.SELLING, MALPAIS);

        assertEquals("Main  ·  Industry  ·  Selling", CharactersDialog.usedFor(MALPAIS, MALPAIS, roles));
        assertEquals("", CharactersDialog.usedFor(SABINA, MALPAIS, roles));
    }
}
