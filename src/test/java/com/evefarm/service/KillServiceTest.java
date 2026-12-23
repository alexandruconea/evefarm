package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.EncounterDao;
import com.evefarm.db.dao.KillDao;
import com.evefarm.db.dao.SettingsDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KillServiceTest {

    private static final long PILOT = 2124165849L;
    private static final String KILL_LOG = String.join("\n",
            "[ 2026.10.02 21:00:00 ] (combat) <color=0xff00ffff><b>100</b> <color=0x77ffffff><font size=10>to</font> "
                    + "<b><color=0xffffffff>Pithi Despoiler</b><font size=10><color=0x77ffffff> - Hits",
            "[ 2026.10.02 21:00:05 ] (bounty) <font size=12><b><color=0xff00aa00>30,000 ISK</b>"
                    + "<color=0x77ffffff> added to next bounty payout");

    @TempDir
    Path gamelogs;
    private Database database;
    private SettingsDao settings;
    private CharacterDao characters;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        settings = new SettingsDao(database);
        settings.set(SettingsDao.GAMELOG_DIRECTORY, gamelogs.toString());
        characters = new CharacterDao(database);
        characters.upsert(PILOT, "Malpais Legate", List.of(), "owner");
    }

    private KillService service(KillDao kills, EncounterDao encounters) {
        NpcCatalogService npcs = mock(NpcCatalogService.class);
        when(npcs.catalog()).thenReturn(NpcCatalog.of(List.of()));
        return new KillService(settings, characters, kills, encounters, npcs);
    }

    @Test
    void aGamelogReadByAnOlderVersionIsReadAgainAndEveryKillOfASecondCounts() throws IOException {
        String log = "20261002_120000_" + PILOT + ".txt";
        String bounty = KILL_LOG.substring(KILL_LOG.lastIndexOf('\n'));
        Files.writeString(gamelogs.resolve(log), KILL_LOG + bounty + bounty);
        KillDao kills = new KillDao(database);
        kills.saveProgress(log, Files.size(gamelogs.resolve(log)), GameLogKillParser.PARSER_VERSION - 1);
        KillService service = service(kills, new EncounterDao(database));

        assertTrue(service.refreshKillsFromLogs());
        assertEquals(Map.of("Pithi Despoiler", 3L), kills.countKillsByNpcName());
        assertFalse(service.refreshKillsFromLogs(), "nothing new in the log");
    }

    @Test
    void aGamelogThatCantBeReadDoesntStopTheOthers() throws IOException {
        String broken = "20261001_120000_" + PILOT + ".txt";
        String fine = "20261002_120000_" + PILOT + ".txt";
        Files.writeString(gamelogs.resolve(broken), KILL_LOG);
        Files.writeString(gamelogs.resolve(fine), KILL_LOG);
        KillDao kills = mock(KillDao.class);
        when(kills.findProgress(broken)).thenThrow(new IllegalStateException("database is busy"));
        when(kills.findProgress(fine)).thenReturn(Optional.empty());

        assertTrue(service(kills, mock(EncounterDao.class)).refreshKillsFromLogs());

        verify(kills).saveProgress(fine, Files.size(gamelogs.resolve(fine)), GameLogKillParser.PARSER_VERSION);
    }
}
