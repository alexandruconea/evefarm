package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.OAuthConfig;
import com.evefarm.esi.LocationApi;
import com.evefarm.esi.dto.CharacterLocationDto;
import com.evefarm.model.EveCharacter;
import com.evefarm.service.CharacterLocationService.Located;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CharacterLocationServiceTest {

    private static final EveCharacter TRADER = character(1, "Trader", List.of(OAuthConfig.LOCATION_SCOPE));
    private static final EveCharacter SCOUT = character(2, "Scout", List.of("esi-wallet.read_character_wallet.v1"));
    private static final EveCharacter MINER = character(3, "Miner", List.of(OAuthConfig.LOCATION_SCOPE));

    private final AuthService authService = mock(AuthService.class);
    private final CharacterService characterService = mock(CharacterService.class);
    private final LocationApi locationApi = mock(LocationApi.class);
    private final CharacterLocationService service = new CharacterLocationService(authService, characterService,
            locationApi);

    private static EveCharacter character(long id, String name, List<String> scopes) {
        return new EveCharacter(id, name, scopes, Instant.EPOCH);
    }

    @BeforeEach
    void setUp() {
        when(characterService.listCharactersMainFirst()).thenReturn(List.of(TRADER, SCOUT, MINER));
        when(authService.getValidAccessToken(1)).thenReturn("token 1");
        when(authService.getValidAccessToken(3)).thenReturn("token 3");
        doReturn(new CharacterLocationDto(JITA)).when(locationApi).getLocation(1, "token 1");
        doReturn(new CharacterLocationDto(AMARR)).when(locationApi).getLocation(3, "token 3");
    }

    @Test
    void charactersComeInTheirOrderAndOneWithoutThePermissionIsNotAskedFor() {
        assertEquals(List.of(new Located(TRADER, JITA, true), new Located(SCOUT, null, false),
                new Located(MINER, AMARR, true)), service.locate());
        verify(authService, never()).getValidAccessToken(2);
        verify(locationApi, never()).getLocation(eq(2L), any());
    }

    @Test
    void oneThatCantBeReadDoesNotHideTheOthersAndIsLoggedOnce() {
        List<LogRecord> logged = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                logged.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(CharacterLocationService.class.getName());
        logger.addHandler(handler);
        try {
            doThrow(new IllegalStateException("EVE is down")).when(locationApi).getLocation(1, "token 1");
            assertEquals(List.of(new Located(TRADER, null, true), new Located(SCOUT, null, false),
                    new Located(MINER, AMARR, true)), service.locate());
            service.locate();
            assertEquals(1, logged.size());

            doReturn(new CharacterLocationDto(JITA)).when(locationApi).getLocation(1, "token 1");
            assertEquals(JITA, service.locate().getFirst().systemId());
            doThrow(new IllegalStateException("EVE is down")).when(locationApi).getLocation(1, "token 1");
            service.locate();
            assertEquals(2, logged.size());
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    void withoutCharactersNothingIsAsked() {
        when(characterService.listCharactersMainFirst()).thenReturn(List.of());

        assertEquals(List.of(), service.locate());
    }
}
