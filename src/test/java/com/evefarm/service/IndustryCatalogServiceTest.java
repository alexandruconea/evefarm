package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.IndustryCatalogDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.FuzzworkApi;
import com.evefarm.esi.SkillCatalogApi;
import com.evefarm.esi.dto.TypeDetailsDto;
import com.evefarm.model.BlueprintChoice;
import com.evefarm.model.Decryptor;
import com.evefarm.model.IndustryActivity;
import com.evefarm.model.IndustryCatalog;
import com.evefarm.model.IndustryType;
import com.evefarm.model.InventionSource;
import com.evefarm.model.SkillRequirement;
import com.evefarm.model.SolarSystem;
import com.evefarm.model.TechLevel;
import com.evefarm.model.TypeQuantity;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IndustryCatalogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-23T12:00:00Z");

    private static final String ACTIVITIES = "\uFEFF\"typeID\",\"activityID\",\"time\"\n"
            + "\"691\",\"1\",\"6000\"\n\"691\",\"8\",\"63900\"\n\"11400\",\"1\",\"120000\"\n";
    private static final String MATERIALS = "\"typeID\",\"activityID\",\"materialTypeID\",\"quantity\"\n"
            + "\"691\",\"1\",\"34\",\"32000\"\n\"691\",\"8\",\"20171\",\"2\"\n\"11400\",\"1\",\"587\",\"1\"\n";
    private static final String PRODUCTS = "\"typeID\",\"activityID\",\"productTypeID\",\"quantity\"\n"
            + "\"691\",\"1\",\"587\",\"1\"\n\"691\",\"8\",\"11400\",\"10\"\n\"11400\",\"1\",\"11377\",\"1\"\n";
    private static final String PROBABILITIES = "\"typeID\",\"activityID\",\"productTypeID\",\"probability\"\n"
            + "\"691\",\"8\",\"11400\",\"0.30\"\n";
    private static final String SKILLS = "\"typeID\",\"activityID\",\"skillID\",\"level\"\n"
            + "\"691\",\"8\",\"11442\",\"1\"\n";
    private static final String TYPES = "\"typeID\",\"groupID\",\"typeName\",\"published\"\n"
            + "\"34\",\"18\",\"Tritanium\",\"1\"\n\"587\",\"25\",\"Rifter\",\"1\"\n"
            + "\"691\",\"105\",\"Rifter Blueprint\",\"1\"\n"
            + "\"11377\",\"324\",\"Jaguar\",\"1\"\n\"11400\",\"105\",\"Jaguar Blueprint\",\"1\"\n"
            + "\"20171\",\"333\",\"Datacore - Mechanical Engineering\",\"1\"\n\"99999\",\"25\",\"Unused\",\"1\"\n";
    private static final String GROUPS = "\"groupID\",\"categoryID\",\"groupName\"\n\"18\",\"4\",\"Mineral\"\n"
            + "\"25\",\"6\",\"Frigate\"\n\"105\",\"9\",\"Frigate Blueprint\"\n\"324\",\"6\",\"Assault Frigate\"\n"
            + "\"333\",\"17\",\"Datacores\"\n";
    private static final String CATEGORIES = "\"categoryID\",\"categoryName\"\n\"4\",\"Material\"\n\"6\",\"Ship\"\n"
            + "\"9\",\"Blueprint\"\n\"17\",\"Commodity\"\n";
    private static final String SYSTEMS = "\uFEFF\"regionID\",\"solarSystemID\",\"solarSystemName\",\"security\"\n"
            + "\"10000002\",\"30000142\",\"Jita\",\"0.945913\"\n"
            + "\"10000002\",\"30000140\",\"Maurasi\",\"0.902\"\n"
            + "\"10000060\",\"30004759\",\"1DQ1-A\",\"-0.385782\"\n"
            + "\"11000001\",\"31000005\",\"Thera\",\"-0.99\"\n"
            + "\"12000001\",\"32000001\",\"AD001\",\"-1.0\"\n";
    private static final String REGIONS = "\"regionID\",\"regionName\"\n\"10000002\",\"The Forge\"\n"
            + "\"10000060\",\"Delve\"\n\"11000001\",\"G-R00031\"\n\"12000001\",\"ADR01\"\n";

    private static IndustryCatalog catalog() {
        return parse(ACTIVITIES, MATERIALS, PRODUCTS, PROBABILITIES, SKILLS, TYPES, GROUPS, CATEGORIES);
    }

    private static IndustryCatalog parse(String activities, String materials, String products, String probabilities,
                                         String skills, String types, String groups, String categories) {
        return IndustryCatalogService.parse(activities, materials, products, probabilities, skills, types, groups,
                categories, "typeID,parentTypeID,metaGroupID\n", "metaGroupID,metaGroupName\n");
    }

    private static SolarSystem system(String name) {
        return new SolarSystem(name.hashCode(), name, 0.5, "Region");
    }

    @Test
    void theOldBlueprintDataIsUsedWhenTheNewOneCantBeDownloaded() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        IndustryCatalogDao dao = new IndustryCatalogDao(database);
        SettingsDao settings = new SettingsDao(database);
        FuzzworkApi fuzzwork = mock(FuzzworkApi.class);
        when(fuzzwork.fetchStaticDataCsv(anyString())).thenThrow(new IllegalStateException("fuzzwork is down"));
        AtomicReference<Instant> now = new AtomicReference<>(NOW);
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(call -> now.get());
        IndustryCatalogService service = new IndustryCatalogService(fuzzwork, mock(SkillCatalogApi.class), dao,
                settings, clock);

        assertThrows(IllegalStateException.class, service::refreshIfStale, "there is nothing to use yet");
        assertEquals(Optional.empty(), service.oldDataFrom());

        Instant downloaded = NOW.minus(Duration.ofDays(31));
        dao.replaceAll(catalog(), List.of(), IndustryCatalogService.parseSolarSystems(SYSTEMS, REGIONS));
        settings.set(SettingsDao.INDUSTRY_CATALOG_FORMAT, IndustryCatalogService.CATALOG_FORMAT);
        settings.set(SettingsDao.INDUSTRY_CATALOG_IMPORTED_AT, downloaded.toString());
        clearInvocations(fuzzwork);
        assertTrue(service.isStale());

        service.refreshIfStale();
        service.refreshIfStale();

        assertEquals(List.of("Jaguar", "Rifter"), service.manufacturingChoices().stream()
                .map(BlueprintChoice::productName).toList());
        assertEquals(Optional.of(downloaded), service.oldDataFrom());
        verify(fuzzwork, times(1)).fetchStaticDataCsv(anyString());

        now.set(NOW.plus(IndustryCatalogService.RETRY_AFTER));
        service.refreshIfStale();
        verify(fuzzwork, times(2)).fetchStaticDataCsv(anyString());

        settings.set(SettingsDao.INDUSTRY_CATALOG_FORMAT, "2");
        assertThrows(IllegalStateException.class, service::refreshIfStale, "data in an old format can't be used");
    }

    @Test
    void theStaticDataIsReadIntoActivities() {
        IndustryCatalog catalog = catalog();

        IndustryActivity invention = catalog.activities().stream()
                .filter(activity -> activity.blueprintId() == 691 && activity.activityId() == 8)
                .findFirst().orElseThrow();
        assertEquals(63_900, invention.timeSeconds());
        assertEquals(List.of(new TypeQuantity(20171, 2)), invention.materials());
        assertEquals(List.of(new TypeQuantity(11400, 10)), invention.products());
        assertEquals(0.30, invention.probability(11400), 1e-12);
        assertEquals(List.of(new SkillRequirement(11442, 1)), invention.skills());
        assertEquals(3, catalog.activities().size());
    }

    @Test
    void onlyTypesTheBlueprintsUseAreKept() {
        Map<Integer, IndustryType> types = catalog().types().stream()
                .collect(Collectors.toMap(IndustryType::typeId, type -> type));

        assertFalse(types.containsKey(99999));
        assertEquals(new IndustryType(11377, "Jaguar", "Assault Frigate", "Ship", true, null, 324, 6), types.get(11377));
        assertEquals("Blueprint", types.get(691).categoryName());
    }

    @Test
    void tech3IsInventedFromEveryRelicWithTheBestChanceFirst() {
        IndustryCatalog relics = parse(
                csv("typeID,activityID,time", "30187,8,3600", "30562,8,3600", "45705,1,10000"),
                csv("typeID,activityID,materialTypeID,quantity", "30187,8,20114,3", "30562,8,20114,3",
                        "45705,1,34,100"),
                csv("typeID,activityID,productTypeID,quantity", "30562,8,45705,3", "30187,8,45705,20",
                        "45705,1,45700,1"),
                csv("typeID,activityID,productTypeID,probability", "30187,8,45705,0.26", "30562,8,45705,0.14"),
                csv("typeID,activityID,skillID,level", "30187,8,3408,1"),
                csv("typeID,groupID,typeName,published", "34,18,Tritanium,1", "30187,990,Intact Thruster Sections,1",
                        "30562,990,Wrecked Thruster Sections,1", "45700,954,Legion Propulsion - Wake Limiter,1",
                        "45705,1112,Legion Propulsion - Wake Limiter Blueprint,1",
                        "20114,333,Datacore - Propulsion Subsystems Engineering,1"),
                csv("groupID,categoryID,groupName", "18,4,Mineral", "990,34,Sleeper Propulsion Relics",
                        "954,32,Propulsion Subsystems", "1112,9,Subsystem Blueprints", "333,17,Datacores"),
                csv("categoryID,categoryName", "4,Material", "9,Blueprint", "17,Commodity", "32,Subsystem",
                        "34,Ancient Relics"));
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        IndustryCatalogDao dao = new IndustryCatalogDao(database);

        dao.replaceAll(relics, List.of(), List.of());

        assertEquals(List.of(new InventionSource(30187, "Intact Thruster Sections", true),
                new InventionSource(30562, "Wrecked Thruster Sections", true)), dao.inventionSources(45705));
        assertEquals(0.14, dao.activity(30562, IndustryActivity.INVENTION).orElseThrow().probability(45705), 1e-12);
    }

    private static String csv(String header, String... rows) {
        StringBuilder text = new StringBuilder();
        for (String line : Stream.concat(Stream.of(header), Arrays.stream(rows)).toList()) {
            text.append('"').append(line.replace(",", "\",\"")).append("\"\n");
        }
        return text.toString();
    }

    @Test
    void theCatalogIsSavedAndReadBack() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        IndustryCatalogDao dao = new IndustryCatalogDao(database);
        Decryptor accelerant = new Decryptor(34201, "Accelerant Decryptor", 1.2, 2, 10, 1);

        List<SolarSystem> systems = IndustryCatalogService.parseSolarSystems(SYSTEMS, REGIONS);

        dao.replaceAll(catalog(), List.of(accelerant), systems);

        assertEquals(systems, dao.solarSystems());
        assertEquals(4, dao.countSolarSystems());
        assertEquals(List.of("Jaguar", "Rifter"), dao.manufacturingChoices().stream()
                .map(BlueprintChoice::productName).toList());
        assertEquals(List.of(new InventionSource(691, "Rifter Blueprint", false)), dao.inventionSources(11400));
        assertEquals(691, dao.producedBy(587).orElseThrow().blueprintId());
        assertEquals(IndustryActivity.MANUFACTURING, dao.producedBy(587).orElseThrow().activityId());
        assertEquals(Optional.empty(), dao.producedBy(34));
        assertEquals(List.of(), dao.inventionSources(691));
        IndustryActivity invention = dao.activity(691, IndustryActivity.INVENTION).orElseThrow();
        assertEquals(0.30, invention.probability(11400), 1e-12);
        assertEquals(List.of(new TypeQuantity(11400, 10)), invention.products());
        assertEquals(List.of(accelerant), dao.decryptors());
        assertEquals(Map.of(587, "Rifter"), dao.names(Set.of(587)));
        assertTrue(dao.countActivities() > 0);
    }

    @Test
    void blueprintsThatOnlyTurnAnItemIntoItselfAreNotOffered() {
        IndustryCatalog catalog = parse(ACTIVITIES + "\"2748\",\"1\",\"300\"\n",
                MATERIALS + "\"2748\",\"1\",\"14343\",\"1\"\n", PRODUCTS + "\"2748\",\"1\",\"14343\",\"1\"\n",
                PROBABILITIES, SKILLS,
                TYPES + "\"2748\",\"105\",\"Silo Blueprint\",\"1\"\n\"14343\",\"25\",\"Silo\",\"1\"\n", GROUPS,
                CATEGORIES);
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        IndustryCatalogDao dao = new IndustryCatalogDao(database);

        dao.replaceAll(catalog, List.of(), List.of());

        assertEquals(List.of("Jaguar", "Rifter"), dao.manufacturingChoices().stream()
                .map(BlueprintChoice::productName).toList());
    }

    @Test
    void eachProductKnowsItsMetaGroupAndCategory() {
        IndustryCatalog catalog = IndustryCatalogService.parse(ACTIVITIES, MATERIALS, PRODUCTS, PROBABILITIES,
                SKILLS, TYPES, GROUPS, CATEGORIES,
                "﻿\"typeID\",\"parentTypeID\",\"metaGroupID\"\n\"587\",\"\",\"1\"\n\"11377\",\"587\",\"2\"\n",
                "\"metaGroupID\",\"metaGroupName\"\n\"1\",\"Tech I\"\n\"2\",\"Tech II\"\n");
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        IndustryCatalogDao dao = new IndustryCatalogDao(database);

        dao.replaceAll(catalog, List.of(), List.of());

        Map<String, BlueprintChoice> choices = dao.manufacturingChoices().stream()
                .collect(Collectors.toMap(BlueprintChoice::productName, choice -> choice));
        assertEquals(new BlueprintChoice(11400, "Jaguar", "Assault Frigate", "Ship", "Tech II"),
                choices.get("Jaguar"));
        assertEquals(TechLevel.TECH_I, choices.get("Rifter").techLevel());
        assertEquals(Map.of(587, "Tech I", 11377, "Tech II"), IndustryCatalogService.metaGroups(
                "typeID,parentTypeID,metaGroupID\n587,,1\n11377,587,2\n99,,7\n",
                "metaGroupID,metaGroupName\n1,Tech I\n2,Tech II\n"), "an unknown meta group is left out");
    }

    @Test
    void solarSystemsKeepTheirRegionAndSkipAbyssalSpace() {
        List<SolarSystem> systems = IndustryCatalogService.parseSolarSystems(SYSTEMS, REGIONS);

        assertEquals(List.of("1DQ1-A", "Jita", "Maurasi", "Thera"), systems.stream().map(SolarSystem::name).toList());
        assertEquals(new SolarSystem(30000142, "Jita", 0.945913, "The Forge"), systems.get(1));
        assertEquals("Delve", systems.getFirst().regionName());
    }

    @Test
    void suggestionsPutShortNamesThatStartWithTheTextFirst() {
        List<SolarSystem> systems = List.of(system("5V-BJI"), system("JI-1UQ"), system("Jinizu"), system("Jita"),
                system("Maurasi"));

        assertEquals(List.of("Jita", "JI-1UQ", "Jinizu", "5V-BJI"),
                IndustryCatalogService.matchingSystems(systems, " ji ", 10).stream().map(SolarSystem::name).toList());
        assertEquals(List.of("Jita", "JI-1UQ"),
                IndustryCatalogService.matchingSystems(systems, "JI", 2).stream().map(SolarSystem::name).toList());
        assertEquals(List.of(), IndustryCatalogService.matchingSystems(systems, "  ", 10));
        assertEquals(List.of(), IndustryCatalogService.matchingSystems(systems, "Amarr", 10));
    }

    @Test
    void aDecryptorIsReadFromItsDogmaAttributes() {
        TypeDetailsDto type = new TypeDetailsDto(34201, "Accelerant Decryptor", "", true, null, List.of(
                new TypeDetailsDto.DogmaAttribute(1112, 1.2), new TypeDetailsDto.DogmaAttribute(1113, 2),
                new TypeDetailsDto.DogmaAttribute(1114, 10), new TypeDetailsDto.DogmaAttribute(1124, 1)));

        assertEquals(Optional.of(new Decryptor(34201, "Accelerant Decryptor", 1.2, 2, 10, 1)),
                IndustryCatalogService.toDecryptor(type));
    }
}
