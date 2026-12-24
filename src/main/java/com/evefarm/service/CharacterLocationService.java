package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.OAuthConfig;
import com.evefarm.esi.LocationApi;
import com.evefarm.model.EveCharacter;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class CharacterLocationService {

    private static final Logger LOG = Logger.getLogger(CharacterLocationService.class.getName());
    private static final int PARALLEL_REQUESTS = 5;

    public record Located(EveCharacter character, Long systemId, boolean allowed) {
    }

    private final AuthService authService;
    private final CharacterService characterService;
    private final LocationApi locationApi;
    private final Set<Long> notFound = ConcurrentHashMap.newKeySet();

    public CharacterLocationService(AuthService authService, CharacterService characterService,
                                    LocationApi locationApi) {
        this.authService = authService;
        this.characterService = characterService;
        this.locationApi = locationApi;
    }

    public List<Located> locate() {
        List<EveCharacter> characters = characterService.listCharactersMainFirst();
        if (characters.isEmpty()) {
            return List.of();
        }
        List<Future<Located>> pending = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(
                Math.min(PARALLEL_REQUESTS, characters.size()))) {
            characters.forEach(character -> pending.add(executor.submit(() -> locate(character))));
        }
        return pending.stream().map(Future::resultNow).toList();
    }

    private Located locate(EveCharacter character) {
        if (character.scopes() == null || !character.scopes().contains(OAuthConfig.LOCATION_SCOPE)) {
            return new Located(character, null, false);
        }
        try {
            long system = locationApi.getLocation(character.characterId(),
                    authService.getValidAccessToken(character.characterId())).solarSystemId();
            notFound.remove(character.characterId());
            return new Located(character, system, true);
        } catch (RuntimeException e) {
            if (notFound.add(character.characterId())) {
                LOG.log(Level.WARNING, "Couldn't read where " + character.characterName() + " is", e);
            }
            return new Located(character, null, true);
        }
    }
}
