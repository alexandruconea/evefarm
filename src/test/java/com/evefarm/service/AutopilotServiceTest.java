package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.OAuthConfig;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.esi.AutopilotApi;
import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AutopilotServiceTest {

    private static final long HAULER = 1;
    private static final long SCOUT = 2;

    private final AuthService authService = mock(AuthService.class);
    private final CharacterDao characterDao = mock(CharacterDao.class);
    private final AutopilotApi api = mock(AutopilotApi.class);
    private final AutopilotService service = new AutopilotService(authService, characterDao, api);
    private final List<String> sent = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        when(characterDao.listAll()).thenReturn(List.of(
                new EveCharacter(HAULER, "Hauler", List.of(OAuthConfig.WAYPOINT_SCOPE), Instant.EPOCH),
                new EveCharacter(SCOUT, "Scout", List.of(OAuthConfig.LOCATION_SCOPE), Instant.EPOCH)));
        when(authService.getValidAccessToken(HAULER)).thenReturn("token");
        doAnswer(call -> sent.add(call.getArgument(0) + (call.<Boolean>getArgument(1) ? " instead" : " after")
                + " with " + call.getArgument(2))).when(api).addWaypoint(anyLong(), anyBoolean(), any());
    }

    @Test
    void theFirstStopReplacesWhatIsThereAndTheOthersFollowInOrder() {
        assertEquals(3, service.send(HAULER, List.of(PERIMETER, ASHAB, AMARR), true));

        assertEquals(List.of(PERIMETER + " instead with token", ASHAB + " after with token",
                AMARR + " after with token"), sent);
    }

    @Test
    void aWaypointLeavesTheOthersWhereTheyAre() {
        assertEquals(1, service.send(HAULER, List.of(JITA), false));

        assertEquals(List.of(JITA + " after with token"), sent);
    }

    @Test
    void aCharacterAddedWithoutThePermissionHasToBeAddedAgain() {
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> service.send(SCOUT, List.of(JITA), true));

        assertEquals("Add Scout again (File > Characters... > Add Character...) so Isolated Tech may set its "
                + "destination.", refused.getMessage());
        assertEquals(List.of(), sent);
    }

    @Test
    void aFailureHalfwayEndsTheRouteThere() {
        doThrow(new EsiException(502, "")).when(api).addWaypoint(eq(ASHAB), anyBoolean(), any());

        assertEquals(1, service.send(HAULER, List.of(PERIMETER, ASHAB, AMARR), true));

        assertEquals(List.of(PERIMETER + " instead with token"), sent);
    }

    @Test
    void nothingSentIsAFailure() {
        doThrow(new EsiException(502, "")).when(api).addWaypoint(eq(PERIMETER), anyBoolean(), any());

        assertThrows(EsiException.class, () -> service.send(HAULER, List.of(PERIMETER, AMARR), true));

        assertEquals(List.of(), sent);
    }

    @Test
    @Timeout(20)
    void whatYouSetWhileARouteIsBeingSentWaitsForItsTurn() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch goOn = new CountDownLatch(1);
        doAnswer(call -> {
            started.countDown();
            goOn.await();
            return sent.add("Perimeter");
        }).when(api).addWaypoint(eq(PERIMETER), anyBoolean(), any());
        Thread route = Thread.ofPlatform().start(() -> service.send(HAULER, List.of(PERIMETER, AMARR), true));
        started.await();
        Thread other = Thread.ofPlatform().start(() -> service.send(HAULER, List.of(JITA), false));
        while (other.getState() != Thread.State.WAITING && other.isAlive()) {
            Thread.sleep(2);
        }

        goOn.countDown();
        route.join();
        other.join();

        assertEquals(List.of("Perimeter", AMARR + " after with token", JITA + " after with token"), sent);
    }
}
