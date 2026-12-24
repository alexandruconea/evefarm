package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.CharacterSkillDao;
import com.evefarm.db.dao.JumpShipDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.SkillCatalogApi;
import com.evefarm.esi.dto.TypeDetailsDto;
import com.evefarm.esi.dto.TypeGroupDto;
import com.evefarm.model.CharacterAttributes;
import com.evefarm.model.CharacterSkills;
import com.evefarm.model.JumpPilot;
import com.evefarm.model.OwnedSkill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.HELIUM;
import static com.evefarm.model.JumpShipFixture.NITROGEN;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JumpServiceTest {

    private static final Instant START = Instant.parse("2026-12-24T12:00:00Z");
    private static final Instant A_MONTH_LATER = START.plus(Duration.ofDays(31));
    private static final int SHIPS = 6;
    private static final int FRIGATES = 25;
    private static final int RIFTER = 587;
    private static final int SLASHER = 585;
    private static final int UNPUBLISHED_CARRIER = 23_758;
    private static final long HAULER = 90_000_001L;
    private static final long NEWCOMER = 90_000_002L;

    private final SkillCatalogApi api = mock(SkillCatalogApi.class);
    private final PriceService prices = mock(PriceService.class);
    private final Clock clock = mock(Clock.class);
    private Database database;
    private JumpService service;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        now(START);
        doReturn(List.of(FRIGATES, ARCHON.groupId(), RHEA.groupId())).when(api).listGroupIds(SHIPS);
        group(FRIGATES, "Frigate", RIFTER, SLASHER);
        group(ARCHON.groupId(), ARCHON.group(), UNPUBLISHED_CARRIER, ARCHON.typeId());
        group(RHEA.groupId(), RHEA.group(), RHEA.typeId());
        type(RIFTER, "Rifter", true, null, attribute(12, 3));
        type(UNPUBLISHED_CARRIER, "Archon Prototype", false, null);
        type(ARCHON.typeId(), "Archon", true, null, attribute(866, HELIUM.typeId()), attribute(867, 3.5),
                attribute(868, 3_000), attribute(1549, 3_000), attribute(1970, 1), attribute(1971, 1),
                attribute(12, 7), attribute(182, 20_533), attribute(277, 1), attribute(183, 24_311),
                attribute(278, 1));
        type(RHEA.typeId(), "Rhea", true, null, attribute(866, NITROGEN.typeId()), attribute(867, 5),
                attribute(868, 10_000), attribute(1312, -10), attribute(1549, 12_000), attribute(1971, 0.1),
                attribute(12, 3), attribute(182, 20_526), attribute(277, 4), attribute(183, 29_029),
                attribute(278, 1), attribute(184, 21_611), attribute(279, 1));
        type(HELIUM.typeId(), HELIUM.name(), true, HELIUM.volume());
        type(NITROGEN.typeId(), NITROGEN.name(), true, NITROGEN.volume());
        service = service();
    }

    private void now(Instant time) {
        when(clock.instant()).thenReturn(time);
    }

    private void group(int groupId, String name, Integer... types) {
        doReturn(new TypeGroupDto(name, true, List.of(types))).when(api).getGroup(groupId);
    }

    private void type(int typeId, String name, boolean published, Double volume,
                      TypeDetailsDto.DogmaAttribute... attributes) {
        doReturn(new TypeDetailsDto(typeId, name, "", published, volume, List.of(attributes))).when(api)
                .getType(typeId);
    }

    private static TypeDetailsDto.DogmaAttribute attribute(int id, double value) {
        return new TypeDetailsDto.DogmaAttribute(id, value);
    }

    private JumpService service() {
        SettingsDao settings = new SettingsDao(database);
        return new JumpService(api, new JumpShipDao(database), settings,
                new CharacterService(null, new CharacterDao(database), settings), new CharacterSkillDao(database),
                prices, clock);
    }

    private void downloaded(int count) {
        verify(api, times(count)).listGroupIds(SHIPS);
    }

    @Test
    void theShipsWithAJumpDriveComeFromEve() {
        assertEquals(Optional.of(List.of(RHEA, ARCHON)), service.refreshIfStale());

        assertEquals(List.of(RHEA, ARCHON), service.savedShips());
        verify(api, never()).getType(SLASHER);
    }

    @Test
    void theShipsAreDownloadedAgainOnlyAfterAMonth() {
        service.refreshIfStale();

        assertEquals(Optional.empty(), service().refreshIfStale());
        downloaded(1);
        now(A_MONTH_LATER);
        assertTrue(service.refreshIfStale().isPresent());
        downloaded(2);
    }

    @Test
    void theOldShipsAreUsedWhileTheNewOnesCantBeDownloaded() {
        service.refreshIfStale();
        doThrow(new IllegalStateException("EVE is down")).when(api).getGroup(RHEA.groupId());
        now(A_MONTH_LATER);

        assertEquals(Optional.empty(), service.refreshIfStale());
        assertEquals(Optional.empty(), service.refreshIfStale());
        downloaded(2);
        assertEquals(List.of(RHEA, ARCHON), service.savedShips());

        doReturn(new TypeGroupDto(RHEA.group(), true, List.of())).when(api).getGroup(RHEA.groupId());
        now(A_MONTH_LATER.plus(JumpService.RETRY_AFTER));
        assertEquals(Optional.of(List.of(ARCHON)), service.refreshIfStale());
    }

    @Test
    void withoutAnyShipsTheFailureIsReported() {
        doReturn(List.of(FRIGATES)).when(api).listGroupIds(SHIPS);

        assertThrows(IllegalStateException.class, service::refreshIfStale);
        assertThrows(IllegalStateException.class, service::refreshIfStale);
        downloaded(2);
    }

    @Test
    void everyCharacterComesWithTheLevelsTheyCanUseNow() {
        CharacterDao characters = new CharacterDao(database);
        characters.upsert(NEWCOMER, "Newcomer", List.of(), "owner");
        characters.upsert(HAULER, "Space Hauler", List.of(), "owner");
        new SettingsDao(database).set(SettingsDao.MAIN_CHARACTER_ID, String.valueOf(HAULER));
        new CharacterSkillDao(database).save(new CharacterSkills(HAULER, List.of(new OwnedSkill(20_526, 1, 5, 4),
                new OwnedSkill(21_611, 1, 5, 5), new OwnedSkill(21_610, 1, 4, 4), new OwnedSkill(29_029, 1, 3, 2)),
                CharacterAttributes.NONE, List.of(), 4, 0, null, null, null, START.toString()));

        List<JumpPilot> pilots = service.pilots();

        assertEquals(List.of("Space Hauler", "Newcomer"), pilots.stream().map(JumpPilot::name).toList());
        JumpPilot hauler = pilots.getFirst();
        assertEquals(Map.of(20_526, 4, 21_611, 5, 21_610, 4, 29_029, 2), hauler.levels());
        assertTrue(hauler.canFly(RHEA));
        assertFalse(hauler.canFly(ARCHON));
        assertFalse(pilots.getLast().hasSkills());
    }

    @Test
    void theFuelIsPricedLikeEverythingElse() {
        service.refreshIfStale();
        when(prices.getUnitPrice(HELIUM.typeId())).thenReturn(OptionalDouble.empty());
        when(prices.getUnitPrice(NITROGEN.typeId())).thenReturn(OptionalDouble.of(812.5));

        assertEquals(Map.of(NITROGEN.typeId(), 812.5), service.fuelPrices());
        verify(prices).ensureFreshPrices(Set.of(HELIUM.typeId(), NITROGEN.typeId()));
    }
}
