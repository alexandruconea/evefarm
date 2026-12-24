package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.AcceleratorDao;
import com.evefarm.db.dao.ImplantBonusDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.SkillCatalogDao;
import com.evefarm.esi.EsiException;
import com.evefarm.esi.SkillCatalogApi;
import com.evefarm.esi.dto.TypeDetailsDto;
import com.evefarm.model.Accelerator;
import com.evefarm.model.CharacterAttributes;
import com.evefarm.model.SkillInfo;
import com.evefarm.model.SkillRequirement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillCatalogServiceTest {

    private final SkillCatalogApi api = mock(SkillCatalogApi.class);
    private SettingsDao settings;
    private SkillCatalogDao skills;
    private AcceleratorDao accelerators;
    private SkillCatalogService service;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        settings = new SettingsDao(database);
        skills = new SkillCatalogDao(database);
        accelerators = new AcceleratorDao(database);
        service = new SkillCatalogService(api, skills, new ImplantBonusDao(database), accelerators, settings);
        when(api.listGroupIds(anyInt())).thenThrow(new EsiException(503, "down"));
        when(api.getGroup(anyInt())).thenThrow(new EsiException(503, "down"));
    }

    private static TypeDetailsDto.DogmaAttribute attribute(int id, double value) {
        return new TypeDetailsDto.DogmaAttribute(id, value);
    }

    @Test
    void aSkillIsReadFromItsDogmaAttributes() {
        TypeDetailsDto type = new TypeDetailsDto(3304, "Medium Hybrid Turret",
                "Operation of <b>medium</b> hybrid turrets.<br>5% bonus.", true, null, List.of(
                attribute(275, 3), attribute(180, 167), attribute(181, 168),
                attribute(182, 3301), attribute(277, 3), attribute(183, 3300), attribute(278, 2)));

        SkillInfo skill = SkillCatalogService.toSkill(type, "Gunnery");

        assertEquals(3, skill.rank());
        assertEquals(CharacterAttributes.PERCEPTION, skill.primaryAttribute());
        assertEquals(CharacterAttributes.WILLPOWER, skill.secondaryAttribute());
        assertEquals(List.of(new SkillRequirement(3301, 3), new SkillRequirement(3300, 2)), skill.requirements());
        assertEquals("Operation of medium hybrid turrets.\n5% bonus.", skill.description());
    }

    @Test
    void theOldListsAreUsedWhenTheNewOnesCantBeDownloaded() {
        SkillInfo gunnery = new SkillInfo(3300, "Gunnery", "Gunnery", "", 1, CharacterAttributes.PERCEPTION,
                CharacterAttributes.WILLPOWER, List.of());
        Accelerator accelerator = new Accelerator(1, "Basic Cerebral Accelerator", 6, 24);
        skills.replaceAll(List.of(gunnery));
        accelerators.replaceCatalog(List.of(accelerator));
        String longAgo = Instant.now().minus(Duration.ofDays(40)).toString();
        settings.set(SettingsDao.SKILL_CATALOG_IMPORTED_AT, longAgo);
        settings.set(SettingsDao.ACCELERATOR_CATALOG_IMPORTED_AT, longAgo);

        service.refreshIfStale();
        service.refreshIfStale();

        assertEquals(Map.of(3300, gunnery), service.catalog());
        verify(api, times(1)).listGroupIds(anyInt());
        assertEquals(List.of(accelerator), service.accelerators());
        assertEquals(List.of(accelerator), service.accelerators());
        verify(api, times(1)).getGroup(anyInt());
    }

    @Test
    void withoutAnyListTheFailureIsReported() {
        assertThrows(EsiException.class, service::refreshIfStale);
        assertThrows(EsiException.class, service::accelerators);
    }

    @Test
    void anImplantGivesItsAttributeBonuses() {
        assertEquals(new CharacterAttributes(0, 4, 0, 0, 0),
                SkillCatalogService.bonusOf(Map.of(176, 4.0, 1083, 0.0)));
    }
}
