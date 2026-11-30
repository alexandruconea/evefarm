package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.CharacterIdentity;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.CharacterRole;
import com.evefarm.model.EveCharacter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class CharacterService {

    private final AuthService authService;
    private final CharacterDao characterDao;
    private final SettingsDao settingsDao;

    public CharacterService(AuthService authService, CharacterDao characterDao, SettingsDao settingsDao) {
        this.authService = authService;
        this.characterDao = characterDao;
        this.settingsDao = settingsDao;
    }

    public CharacterIdentity addCharacter(boolean corporation) throws Exception {
        return authService.startLoginFlow(corporation);
    }

    public void removeCharacter(long characterId) {
        characterDao.remove(characterId);
        authService.forget(characterId);
        if (mainCharacterId().filter(main -> main == characterId).isPresent()) {
            settingsDao.set(SettingsDao.MAIN_CHARACTER_ID, "");
        }
        for (CharacterRole role : CharacterRole.values()) {
            if (roleCharacterId(role).filter(chosen -> chosen == characterId).isPresent()) {
                setRoleCharacter(role, null);
            }
        }
    }

    public List<EveCharacter> listCharacters() {
        return characterDao.listAll();
    }

    public List<EveCharacter> listCharactersMainFirst() {
        return mainFirst(listCharacters(), mainCharacterId().orElse(null));
    }

    public Optional<Long> mainCharacterId() {
        return characterId(SettingsDao.MAIN_CHARACTER_ID);
    }

    public void setMainCharacter(long characterId) {
        settingsDao.set(SettingsDao.MAIN_CHARACTER_ID, String.valueOf(characterId));
    }

    public Optional<Long> roleCharacterId(CharacterRole role) {
        return characterId(key(role));
    }

    public void setRoleCharacter(CharacterRole role, Long characterId) {
        settingsDao.set(key(role), characterId == null ? "" : String.valueOf(characterId));
    }

    public Optional<EveCharacter> characterFor(CharacterRole role) {
        return chosenOrMain(listCharactersMainFirst(), roleCharacterId(role).orElse(null));
    }

    static Optional<EveCharacter> chosenOrMain(List<EveCharacter> mainFirst, Long chosenId) {
        return mainFirst.stream().filter(character -> chosenId != null && character.characterId() == chosenId)
                .findFirst().or(() -> mainFirst.stream().findFirst());
    }

    private static String key(CharacterRole role) {
        return switch (role) {
            case INDUSTRY -> SettingsDao.INDUSTRY_CHARACTER_ID;
            case SELLING -> SettingsDao.SELLING_CHARACTER_ID;
        };
    }

    private Optional<Long> characterId(String key) {
        try {
            return settingsDao.get(key).filter(value -> !value.isBlank()).map(Long::parseLong);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    static List<EveCharacter> mainFirst(List<EveCharacter> characters, Long mainCharacterId) {
        if (mainCharacterId == null) {
            return characters;
        }
        List<EveCharacter> ordered = new ArrayList<>(characters);
        ordered.sort(Comparator.comparing(character -> character.characterId() != mainCharacterId));
        return ordered;
    }
}
