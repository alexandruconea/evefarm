package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.service.CharacterLocationService;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.CharacterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class StarMapFollowerTest {

    private static final EveCharacter HAULER = new EveCharacter(1, "Hauler", List.of(), Instant.EPOCH);
    private static final EveCharacter SCOUT = new EveCharacter(2, "Scout", List.of(), Instant.EPOCH);

    private final CharacterLocationService locations = mock(CharacterLocationService.class);
    private final CharacterService characters = mock(CharacterService.class);
    private final List<Located> found = new CopyOnWriteArrayList<>();
    private final List<String> changes = new CopyOnWriteArrayList<>();
    private StarMapFollower follower;
    private boolean watched;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        SettingsDao settings = new SettingsDao(database);
        when(characters.listCharactersMainFirst()).thenReturn(List.of(HAULER, SCOUT));
        doReturn(new Located(HAULER, JITA, true)).when(locations).locate(HAULER);
        doReturn(new Located(SCOUT, AMARR, true)).when(locations).locate(SCOUT);
        onScreen(() -> {
            follower = new StarMapFollower(locations, characters, settings, () -> watched, found::add,
                    () -> changes.add(follower.followed() == null ? "nobody" : follower.followed().characterName()));
            follower.reload();
        });
    }

    private static void onScreen(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void until(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plusSeconds(10);
        boolean[] met = new boolean[1];
        do {
            Thread.sleep(2);
            onScreen(() -> met[0] = condition.getAsBoolean());
        } while (!met[0] && Instant.now().isBefore(deadline));
        assertTrue(met[0]);
    }

    private void choose(String name) {
        Stream.of(follower.chooser().getComponents()).filter(CharacterCombo.class::isInstance)
                .map(CharacterCombo.class::cast).findFirst().orElseThrow().setSelectedItem(name);
    }

    @Test
    void nobodyIsAskedForUntilYouChooseSomeone() throws Exception {
        onScreen(() -> {
            assertNull(follower.followed());
            follower.ask();
            assertEquals(0, follower.waitMillis());
        });

        verifyNoInteractions(locations);
    }

    @Test
    void theChosenCharacterIsAskedForAgainAndAgain() throws Exception {
        onScreen(() -> choose("Scout"));

        until(() -> found.equals(List.of(new Located(SCOUT, AMARR, true))));
        onScreen(() -> assertEquals(StarMapFollower.ASK_MILLIS, follower.waitMillis()));
        assertEquals(List.of("Scout"), changes);

        onScreen(() -> choose(StarMapFollower.NOBODY));
        onScreen(() -> assertEquals(0, follower.waitMillis()));
        assertEquals(List.of("Scout", "nobody"), changes);
    }

    @Test
    void afterAFailureEveIsLeftAloneForLonger() throws Exception {
        doReturn(new Located(SCOUT, null, true)).when(locations).locate(SCOUT);
        onScreen(() -> choose("Scout"));
        until(() -> follower.waitMillis() == StarMapFollower.AFTER_FAILURE_MILLIS);

        doThrow(new IllegalStateException("no")).when(locations).locate(HAULER);
        onScreen(() -> choose("Hauler"));
        until(() -> follower.waitMillis() == StarMapFollower.AFTER_FAILURE_MILLIS);
        assertEquals(1, found.size());
    }

    @Test
    void anAnswerAboutTheCharacterYouLeftIsIgnoredAndNobodyIsAskedForTwiceAtOnce() throws Exception {
        CountDownLatch answer = new CountDownLatch(1);
        doAnswer(call -> {
            answer.await();
            return new Located(SCOUT, AMARR, true);
        }).when(locations).locate(SCOUT);
        onScreen(() -> {
            choose("Scout");
            follower.ask();
            follower.ask();
        });
        verify(locations, timeout(10_000)).locate(SCOUT);

        onScreen(() -> choose("Hauler"));
        until(() -> !found.isEmpty());
        answer.countDown();
        Thread.sleep(50);
        onScreen(() -> assertEquals(List.of(new Located(HAULER, JITA, true)), found));
        verify(locations).locate(HAULER);
        verifyNoMoreInteractions(locations);
    }

    @Test
    void anAnswerThatComesAfterYouStoppedFollowingIsIgnored() throws Exception {
        CountDownLatch answer = new CountDownLatch(1);
        doAnswer(call -> {
            answer.await();
            return new Located(SCOUT, AMARR, true);
        }).when(locations).locate(SCOUT);
        onScreen(() -> choose("Scout"));
        verify(locations, timeout(10_000)).locate(SCOUT);

        onScreen(() -> choose(StarMapFollower.NOBODY));
        answer.countDown();
        Thread.sleep(50);
        onScreen(() -> assertEquals(0, follower.waitMillis()));
        assertEquals(List.of(), found);
    }

    @Test
    void whileNobodySeesTheMapEveIsNotAsked() throws Exception {
        onScreen(() -> choose("Scout"));
        until(() -> found.size() == 1);

        onScreen(() -> {
            follower.askIfWatched();
            assertEquals(StarMapFollower.ASK_MILLIS, follower.waitMillis());
        });
        Thread.sleep(50);
        verify(locations).locate(SCOUT);

        onScreen(() -> {
            watched = true;
            follower.askIfWatched();
        });
        until(() -> found.size() == 2);
    }

    @Test
    void theMainCharacterIsFollowedWhenSomebodyHasToBe() throws Exception {
        onScreen(follower::followSomebody);
        until(() -> found.equals(List.of(new Located(HAULER, JITA, true))));

        onScreen(() -> {
            choose("Scout");
            follower.followSomebody();
            assertEquals(SCOUT, follower.followed());
        });
        assertEquals(List.of("Hauler", "Scout"), changes);
    }

    @Test
    void withoutCharactersThereIsNobodyToFollow() throws Exception {
        when(characters.listCharactersMainFirst()).thenReturn(List.of());

        onScreen(() -> {
            follower.followSomebody();
            assertNull(follower.followed());
        });

        verifyNoInteractions(locations);
    }

    @Test
    void aCharacterYouRemoveIsNoLongerFollowed() throws Exception {
        onScreen(() -> choose("Scout"));
        until(() -> !found.isEmpty());
        when(characters.listCharactersMainFirst()).thenReturn(List.of(HAULER));

        onScreen(() -> {
            follower.reload();
            assertNull(follower.followed());
            assertEquals(0, follower.waitMillis());
        });
        assertEquals(List.of("Scout", "nobody"), changes);
        verify(locations).locate(any(EveCharacter.class));
    }
}
