package com.evefarm.service;

import com.evefarm.db.dao.CharacterDao;
import com.evefarm.model.EveCharacter;

final class CharacterScopes {

    static void require(CharacterDao characterDao, long characterId, String scope, String action) {
        EveCharacter character = characterDao.listAll().stream()
                .filter(candidate -> candidate.characterId() == characterId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Character " + characterId + " isn't added"));
        if (character.scopes() == null || !character.scopes().contains(scope)) {
            throw new IllegalStateException("Add " + character.characterName() + " again (File > Characters... > "
                    + "Add Character...) so Isolated Tech may " + action + ".");
        }
    }

    private CharacterScopes() {
    }
}
