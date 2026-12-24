package com.evefarm.ui;

import com.evefarm.model.EveCharacter;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;

import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JList;
import javax.swing.ListSelectionModel;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class CharacterSelection {

    private final CharacterService characterService;
    private final JCheckBox allProfilesCheckBox = new JCheckBox("All Profiles", true);
    private final DefaultListModel<EveCharacter> characterListModel = new DefaultListModel<>();
    private final JList<EveCharacter> characterList;
    private Long mainCharacterId;

    CharacterSelection(CharacterService characterService, ItemIconService icons, Runnable onChange) {
        this.characterService = characterService;
        characterList = TileList.of(characterListModel, character -> new TileList.Look(
                MainCharacterMarks.portrait(icons, mainCharacterId, character.characterId(),
                        ItemIconService.RENDER_SIZE), character.characterName()));
        allProfilesCheckBox.addActionListener(e -> {
            characterList.setEnabled(!allProfilesCheckBox.isSelected());
            onChange.run();
        });
        characterList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        characterList.setEnabled(false);
        characterList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onChange.run();
            }
        });
    }

    void addTo(Sidebar sidebar, double shareOfTheRest) {
        sidebar.section("Characters");
        sidebar.row(allProfilesCheckBox);
        sidebar.list(characterList, shareOfTheRest);
    }

    JCheckBox allProfiles() {
        return allProfilesCheckBox;
    }

    JList<EveCharacter> list() {
        return characterList;
    }

    void reload() {
        characterListModel.clear();
        mainCharacterId = characterService.mainCharacterId().orElse(null);
        for (EveCharacter character : characterService.listCharactersMainFirst()) {
            characterListModel.addElement(character);
        }
        if (!characterListModel.isEmpty()) {
            characterList.setSelectionInterval(0, characterListModel.size() - 1);
        }
    }

    Set<Long> selectedIds() {
        List<EveCharacter> characters = allProfilesCheckBox.isSelected() ? characterService.listCharacters()
                : characterList.getSelectedValuesList();
        return characters.stream()
                .map(EveCharacter::characterId)
                .collect(Collectors.toSet());
    }

    String label() {
        if (allProfilesCheckBox.isSelected()) {
            return "All Profiles";
        }
        List<String> names = characterList.getSelectedValuesList().stream()
                .map(EveCharacter::characterName)
                .toList();
        return names.isEmpty() ? "No characters selected" : String.join(", ", names);
    }
}
