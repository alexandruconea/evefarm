package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.AgentDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.FuzzworkApi;
import com.evefarm.model.AgentRow;
import com.evefarm.service.AgentImportService.RawAgent;
import com.evefarm.service.AgentImportService.RawCorporation;
import com.evefarm.service.AgentImportService.RawSolarSystem;
import com.evefarm.service.AgentImportService.RawStation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentImportServiceTest {

    @Test
    void joinsAllReferenceDataIntoAFlatRow() {
        List<RawAgent> agents = List.of(new RawAgent(3008416L, 22, 1000002, 60000004L, 1, 2, false));
        Map<Integer, String> agentTypes = Map.of(2, "BasicAgent");
        Map<Integer, String> divisions = Map.of(22, "Distribution");
        Map<Integer, RawCorporation> corporations = Map.of(1000002, new RawCorporation("CBD Corporation", 500001));
        Map<Integer, String> factions = Map.of(500001, "Caldari State");
        Map<Long, RawStation> stations = Map.of(60000004L, new RawStation("Muvolailen 10 - Moon 3", 30002780));
        Map<Integer, RawSolarSystem> solarSystems = Map.of(30002780, new RawSolarSystem(30002780, "Muvolailen", 0.7, 20000407, 10000033));
        Map<Integer, String> constellations = Map.of(20000407, "IX-DOA");
        Map<Integer, String> regions = Map.of(10000033, "The Forge");
        Map<Long, String> agentNames = Map.of(3008416L, "Kaarira Vaerta");

        List<AgentRow> rows = AgentImportService.buildAgentRows(agents, agentTypes, divisions, corporations,
                factions, stations, solarSystems, constellations, regions, agentNames);

        assertEquals(1, rows.size());
        AgentRow row = rows.get(0);
        assertEquals(3008416L, row.agentId());
        assertEquals("Kaarira Vaerta", row.agentName());
        assertEquals("CBD Corporation", row.corporationName());
        assertEquals("Caldari State", row.factionName());
        assertEquals("Distribution", row.divisionName());
        assertEquals("BasicAgent", row.agentTypeName());
        assertEquals("Muvolailen 10 - Moon 3", row.stationName());
        assertEquals("Muvolailen", row.solarSystemName());
        assertEquals(0.7, row.security());
        assertEquals("IX-DOA", row.constellationName());
        assertEquals("The Forge", row.regionName());
        assertEquals(30002780L, row.solarSystemId());
        assertEquals(20000407L, row.constellationId());
        assertEquals(10000033L, row.regionId());
        assertEquals(1, row.level());
        assertTrue(!row.isLocator());
    }

    @Test
    void theStationsOfTheAgentsAreNamedTheWayEveNamesThem() {
        FuzzworkApi api = mock(FuzzworkApi.class);
        Map.of("agtAgents.csv", """
                agentID,divisionID,corporationID,locationID,level,agentTypeID,isLocator
                3008416,22,1000002,60000004,1,2,0
                """, "agtAgentTypes.csv", "agentTypeID,agentType\n2,BasicAgent\n",
                "crpNPCDivisions.csv", "divisionID,divisionName\n22,Distribution\n",
                "crpNPCCorporations.csv", "corporationID,corporationName,factionID\n1000002,CBD Corporation,500001\n",
                "chrFactions.csv", "factionID,factionName\n500001,Caldari State\n",
                "staStations.csv", """
                stationID,stationName,solarSystemID
                60000004,Muvolailen 10 - Moon 3 - CBD Corporation Storage,30002780
                """, "mapSolarSystems.csv", """
                solarSystemID,solarSystemName,security,constellationID,regionID
                30002780,Muvolailen,0.7,20000407,10000033
                """, "mapConstellations.csv", "constellationID,constellationName\n20000407,Aokinen\n",
                "mapRegions.csv", "regionID,regionName\n10000033,The Citadel\n",
                "invUniqueNames.csv", "itemID,itemName\n3008416,Kaarira Vaerta\n")
                .forEach((file, content) -> when(api.fetchStaticDataCsv(file)).thenReturn(content));
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        AgentDao agents = new AgentDao(database);
        AtomicInteger heard = new AtomicInteger();
        AgentImportService service = new AgentImportService(api, agents, new SettingsDao(database));
        service.addImportListener(heard::incrementAndGet);

        assertEquals(1, service.importAgents());

        assertEquals("Muvolailen X - Moon 3 - CBD Corporation Storage",
                agents.find(3_008_416L).orElseThrow().stationName());
        assertEquals(1, heard.get());
    }

    @Test
    void anAgentWithNoResolvableNameIsSkippedEntirely() {
        List<RawAgent> agents = List.of(new RawAgent(999L, 22, 1000002, 60000004L, 1, 2, false));

        List<AgentRow> rows = AgentImportService.buildAgentRows(agents, Map.of(), Map.of(), Map.of(),
                Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());

        assertEquals(0, rows.size());
    }

    @Test
    void aCorporationWithNoFactionLeavesFactionFieldsNullWithoutFailing() {
        List<RawAgent> agents = List.of(new RawAgent(3008416L, 22, 1000002, 60000004L, 1, 2, false));
        Map<Integer, RawCorporation> corporations = Map.of(1000002, new RawCorporation("InterBus", null));
        Map<Long, String> agentNames = Map.of(3008416L, "Kaarira Vaerta");

        List<AgentRow> rows = AgentImportService.buildAgentRows(agents, Map.of(), Map.of(), corporations,
                Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), agentNames);

        assertEquals(1, rows.size());
        assertEquals("InterBus", rows.get(0).corporationName());
        assertNull(rows.get(0).factionId());
        assertNull(rows.get(0).factionName());
    }

    @Test
    void anUnresolvableStationLeavesLocationFieldsNullWithoutFailing() {
        List<RawAgent> agents = List.of(new RawAgent(3008416L, 22, 1000002, 60000004L, 1, 2, false));
        Map<Long, String> agentNames = Map.of(3008416L, "Kaarira Vaerta");

        List<AgentRow> rows = AgentImportService.buildAgentRows(agents, Map.of(), Map.of(), Map.of(),
                Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), agentNames);

        assertEquals(1, rows.size());
        AgentRow row = rows.get(0);
        assertEquals(60000004L, row.stationId());
        assertNull(row.stationName());
        assertNull(row.solarSystemName());
        assertNull(row.security());
    }
}
