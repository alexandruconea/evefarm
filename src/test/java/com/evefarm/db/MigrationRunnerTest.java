package com.evefarm.db;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class MigrationRunnerTest {

    private static final Map<Integer, String> RELEASED_CHECKSUMS = Map.ofEntries(
            Map.entry(1, "39a52edd3cc640eb21127034aeba6379111f08b768455be616246d4e596f2e71"),
            Map.entry(2, "963fd0c4edf9053bdfb76dd742f7a02f234142effe2d57c215e2473bf7192129"),
            Map.entry(3, "f1c4753aa7f7de92a2414b7927ab1ab356f206824a5383bea37f522b9102054b"),
            Map.entry(4, "11d6a92b80047b79888d3e0e8a0c67bc131d4dbbb6d234d3a8dbfb3fe3333d64"),
            Map.entry(5, "57bb17f5b89a5040eb9fe298433b1f581bc34d95b89b5f1af5e6a040362b96d9"),
            Map.entry(6, "01d1843fa39fc4dca905199f9dba550146a9eb8c158f15e34f2a34a2ff7d8237"),
            Map.entry(7, "7e309b26013f6e3363625c8d3501e6b6ce6d96d78e9a92ee8cd7356166b2748f"),
            Map.entry(8, "41781bf51f9c3862413af2acd5fc8689fc5b7013a5f760969d3a49ed00a10bf1"),
            Map.entry(9, "35d184793ba5a858f74373b5b9e437810b1f9775909eb9df4b5123907e7426b6"),
            Map.entry(10, "b053f97a2b20ede031617528d0944828416b5f7b73f67f32edc45839a50bf931"),
            Map.entry(11, "cd70521961d1ad6fa60bf266b3b88f7b4730669b760020d5f0beb86c273683e4"),
            Map.entry(12, "4c02875ddfa60556f72abb562577a8273fdc5cea7d9ae65c9c2f10f10da42271"),
            Map.entry(13, "6d7b51797f6e7537368d915bab5ddf50acf34b0d61d7872bd6b4f5249c916a73"),
            Map.entry(14, "1c133abedaa13b9ebe5ee9ae7572abc89544d5bb982b2987e583f5c848b33e22"),
            Map.entry(15, "b859f96d84d60e456b8cea54de9c5550b1267f31ed02f3999ee04101301819c4"),
            Map.entry(16, "dbabe815cfe350cd90b705694e796301a3b1d680985a1659cc8fac244823b412"),
            Map.entry(17, "116da5ba10fbde3a623a0bfbe3696e45e838f74e7d577e0d60615442d52b1186"),
            Map.entry(18, "2b525b2b4609604ca5a60bfc4281a1cc58f0ea98ec9fc484408d6558e546f02f"),
            Map.entry(19, "91c1a047e255f62bebf55d344231ab435da7b5561191f45edf8975396a5f2b71"),
            Map.entry(20, "1634f9c0f75b492020fbbd55922dcae64aadf4df37da94be76d4eec4b557678a"),
            Map.entry(21, "de34a0bb24d46955bcbcec0007fb972a99c211f540f0ac4cae1efc994725a098"),
            Map.entry(22, "18b5bb9b4f53c37eb61596caec7135d86e52983fb797b95912bee4319e061222"),
            Map.entry(23, "40ad8b3a4395196bf51075e9f15dc6926c2dee6506e491512d929c1203bf4d41"),
            Map.entry(24, "2622ef4b11558e44ad84ee72dfa2cb910ff7ab1d1dbf07bddaa5e821bc89f7fa"),
            Map.entry(25, "355523e73eab6ff067964361326754f952a295e1eade7b88eaee4b663d08f29d"),
            Map.entry(26, "5956ba759606e785eba0602a1c36d55272ad262d2063cfcebaeff2447e433fda"),
            Map.entry(27, "e6f5c89157848870bfe1285bef6c722e43a827497391b92a6af0b8bb3a9ea39b"),
            Map.entry(28, "246da738044d74d8eec88492f9d0d3146d193eaa18e4f08a707d03c81f65ba8a"),
            Map.entry(29, "9d44e7f398d3669ffcf779fc7639a017d31cc3c74a299248e431275c70d027e2"),
            Map.entry(30, "ca44eef80c21580da0dc1d303634ecd77af48d47af51e0b6c6463f6fe48199d8"),
            Map.entry(31, "6bc5423cb5202b94d411928f221669ed98c2b5df1c3098d2dd6eb75fc4801570"),
            Map.entry(32, "a6412fc1f9793de81a95d0385845c74e0babef8f8af55ea676029283fd4d0fec"),
            Map.entry(33, "a751538802791a7fc885032048e44203b9dc623c380f1547543b339ddfcf1092"),
            Map.entry(34, "5731f48f1f1ac52fe0b7b03832d1f82355a3d5d3825f61568bc752ed40b4f90a"),
            Map.entry(35, "ad5e730cacd9e3a0fb8e71dea29d6b04bce554ec6decf538715e5dbbf8bd3c78"),
            Map.entry(36, "5386869b8988cb51f127e5a6265bdcde8118ddd981b6e39aec901d53e3ed6370"),
            Map.entry(37, "09a319041ad3220db4c965a4d4fedfde30da3a3efd063d5c6e457e5e0600d31d"),
            Map.entry(38, "6ea3cf744f19950a570ae9ebd9757f1264ca18c64418a4129594865711d90681"),
            Map.entry(39, "f2ee306eb036e59d4bf44df3ae37b11c057d583700b7787d8cf1ccd59a87a3f5"),
            Map.entry(40, "b31ec671d3fa24b3920999d316791a7524bef1fe9e1f190243065d61a0d05a42"),
            Map.entry(41, "bf7a2da863ff6404c54da73facec9cd55d24ef3352fb26aad3c2d60f16be365f"),
            Map.entry(42, "c29f22fb1c070b532dc9c276800d864d6c78ae07c6a2342d369e55860bf27214"),
            Map.entry(43, "ed772023965c4a36b3e3c5a46b162df869ee4d6ebfa56222fb2511c02bc4e16b"),
            Map.entry(44, "ac483f84d8cf6a2e053ddfb988b4dd82ff85adf84d93b2fddb0a69b2618b6fd8"),
            Map.entry(45, "454327e666d08adfeb41d3ad27fb847da81e92a40a6b27becd81d9e391e54c82"),
            Map.entry(46, "ce0f49be825f4442601eca1e164f463e70d6be3cbcdfe7f3548d4f2343b9133d"),
            Map.entry(47, "54c735f48ef5afa733aca4db10e7f7b4d2f5c747796c775621e149f9ae366ea2"),
            Map.entry(48, "b55a6a41bbf022fe783446b080ce6413f2aaa2843bc19fdac59437e3ce6e771b"),
            Map.entry(49, "2f78246ef76bf7729fea72853b0d6fb734b0ea128f80882666cd5560de2e8733"),
            Map.entry(50, "012e1a7834f098bfeecb0335f127bc56cc8586b4145d09ce6b17bf0928d220d1"),
            Map.entry(51, "566521b693559e22e59fad38693d377e6ab62b87cb8550d20ecf6bfa8a1e9caa"),
            Map.entry(52, "9f26445a4e8d30a4c01424ce4c60a76c31c2f8afd1b2bddd5569c44b081e5925"),
            Map.entry(53, "7cfe1d124b6dba693fe1b4de355c28b5d49133a95fcb8ea754f2e2a4370a1244"),
            Map.entry(54, "a7d0493ae3eb90d136f547e9caf57416931f49ea481b5981a94cd36bbdd5e8fa"),
            Map.entry(55, "923a1db951f4d707ff8aa42b8b8af4092c9096ed663d6b41688bc6204715e69a"),
            Map.entry(56, "db95f4b120d06a7db953d8ddd8d7a04afdbd9ea32683734e8c0af8ed477e4e7e"),
            Map.entry(57, "083dc45df45cd3df126c075e1c74631139c3fe7978717f63360c6a88200530f8"),
            Map.entry(58, "f18fcd77c308ad4f178141bc94f1a6ea1e173782618daa2fa8ed87b7eef0a678"),
            Map.entry(59, "3f2f0c7d7423fd5e32e7b14457c6db5c0185024230ec0fa305b5a5baeb1ddbce"),
            Map.entry(60, "f04e53e8cc68f50dbe359de09321904c2761e9cac286760f9a2ff36a32330cd8"),
            Map.entry(61, "6477ebd936a617bb89c1d7d241c55200c5eca7f6fd5dae7889e78bb7d02eff0c"),
            Map.entry(62, "52e1ebcac1ecdd83ec80d4d9be278ecca2e3d2cb59fa1af813e3f1118d3da7cc"),
            Map.entry(63, "05c99b2a9207decaed4c22ef575a5df4a08215a0d627f0315a72035240be1622"),
            Map.entry(64, "4914023e4f8be9143e383fe5a4359402fa1b05dd59063a0b9d3616027c320c6a"),
            Map.entry(65, "5295a081df4c09d001dc9a052dca798d4e0b9d3e0f2334999bba955c9fa049b7"));

    @Test
    void semicolonInsideQuotedStringDoesNotSplit() {
        String sql = "INSERT INTO t(name) VALUES ('a;b''c;d');\nSELECT 1;";
        List<String> statements = MigrationRunner.splitStatements(sql);
        assertEquals(2, statements.size());
        assertEquals("INSERT INTO t(name) VALUES ('a;b''c;d')", statements.get(0));
        assertEquals("\nSELECT 1", statements.get(1));
    }

    @Test
    void semicolonsInsideBeginEndBlockDoNotSplit() {
        String sql = "CREATE TRIGGER trg AFTER INSERT ON t BEGIN UPDATE t SET a=1; UPDATE t SET b=2; END;\nSELECT 2;";
        List<String> statements = MigrationRunner.splitStatements(sql);
        assertEquals(2, statements.size());
        assertEquals("CREATE TRIGGER trg AFTER INSERT ON t BEGIN UPDATE t SET a=1; UPDATE t SET b=2; END",
                statements.get(0));
        assertEquals("\nSELECT 2", statements.get(1));
    }

    @Test
    void semicolonInsideLineCommentDoesNotSplit() {
        String sql = "-- this comment has a ; semicolon in it\nSELECT 1;";
        List<String> statements = MigrationRunner.splitStatements(sql);
        assertEquals(1, statements.size());
        assertEquals("-- this comment has a ; semicolon in it\nSELECT 1", statements.get(0));
    }

    @Test
    void blankInputProducesNoStatements() {
        assertEquals(List.of(), MigrationRunner.splitStatements("   \n  "));
    }

    @Test
    void allBundledMigrationsApplyCleanlyAndAreIdempotent() throws SQLException {
        Database database = new Database(":memory:");

        MigrationRunner.run(database);
        MigrationRunner.run(database);

        Connection connection = database.connection();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM schema_version")) {
            assertTrue(rs.next());
            assertTrue(rs.getInt(1) > 0, "expected at least one migration to have been recorded as applied");
        }
    }

    @Test
    void migrationListContainsEverySqlResource() throws Exception {
        try (var files = Files.list(Path.of("src/main/resources/db/migrations"))) {
            List<String> resources = files
                    .filter(path -> path.getFileName().toString().endsWith(".sql"))
                    .map(path -> "db/migrations/" + path.getFileName())
                    .sorted((left, right) -> Integer.compare(version(left), version(right)))
                    .toList();
            assertEquals(resources, MigrationRunner.migrationPaths(),
                    "every migration resource must be registered in order");
        }
    }

    @Test
    void releasedMigrationsAreNeverEdited() throws IOException {
        for (String path : MigrationRunner.migrationPaths()) {
            int version = version(path);
            String actual = MigrationRunner.checksum(resource(path));
            String released = RELEASED_CHECKSUMS.get(version);
            if (released == null) {
                fail("V" + version + " is new: add Map.entry(" + version + ", \"" + actual
                        + "\") to RELEASED_CHECKSUMS");
            }
            assertEquals(released, actual, path + " was edited after it shipped; put the change in a new migration");
        }
    }

    @Test
    void savedMissionAgentColumnsGainTheCorporationAndFaction() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO table_column_state(panel_key, columns_json) VALUES "
                    + "('missionAgents', '[\"missions\",\"agent\",\"isk\"]'), ('other', '[\"agent\"]')");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 50");
        }

        MigrationRunner.run(database);

        try (Statement statement = database.connection().createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT panel_key, columns_json FROM table_column_state ORDER BY panel_key")) {
            assertTrue(rs.next());
            assertEquals("[\"missions\",\"agent\",\"corporation\",\"faction\",\"isk\"]", rs.getString(2));
            assertTrue(rs.next());
            assertEquals("[\"agent\"]", rs.getString(2));
        }
    }

    @Test
    void savedLpPurchaseColumnsGainTheItemIcon() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO table_column_state(panel_key, columns_json) VALUES "
                    + "('lpHoldings', '[\"item\",\"remaining\"]'), "
                    + "('lpLots', '[\"date\",\"character\"]'), "
                    + "('lpStore', '[\"icon\",\"item\"]'), ('other', '[\"item\"]')");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 51");
        }

        MigrationRunner.run(database);

        try (Statement statement = database.connection().createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT panel_key, columns_json FROM table_column_state ORDER BY panel_key")) {
            assertTrue(rs.next());
            assertEquals("[\"icon\",\"item\",\"remaining\"]", rs.getString(2));
            assertTrue(rs.next());
            assertEquals("[\"icon\",\"date\",\"character\"]", rs.getString(2));
            assertTrue(rs.next());
            assertEquals("[\"icon\",\"item\"]", rs.getString(2));
            assertTrue(rs.next());
            assertEquals("[\"item\"]", rs.getString(2));
        }
    }

    @Test
    void savedKillsAreKeptWhenSeveralASecondCanBeSaved() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO characters(character_id, character_name, added_at, enabled) VALUES "
                    + "(7, 'Malpais Legate', '2026-09-01T00:00:00Z', 1)");
            statement.executeUpdate("DROP TABLE character_kills");
            statement.executeUpdate("CREATE TABLE character_kills (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "character_id INTEGER NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE, "
                    + "killed_at TEXT NOT NULL, npc_name TEXT NOT NULL, faction_label TEXT NOT NULL, "
                    + "solar_system TEXT, bounty REAL, UNIQUE(character_id, killed_at, npc_name))");
            statement.executeUpdate("INSERT INTO character_kills(id, character_id, killed_at, npc_name, "
                    + "faction_label, solar_system, bounty) VALUES "
                    + "(3, 7, '2026-10-02T21:00:05Z', 'Pithi Despoiler', 'Guristas Pirates', 'Sosh', 30000)");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 58");
        }

        MigrationRunner.run(database);

        try (Statement statement = database.connection().createStatement();
             ResultSet rs = statement.executeQuery("SELECT id, character_id, killed_at, npc_name, occurrence, "
                     + "faction_label, solar_system, bounty FROM character_kills")) {
            assertTrue(rs.next());
            assertEquals("3 7 2026-10-02T21:00:05Z Pithi Despoiler 1 Guristas Pirates Sosh 30000.0",
                    String.join(" ", rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)));
            assertFalse(rs.next());
        }
    }

    @Test
    void theStationsOfSavedAgentsAreNamedTheWayEveNamesThem() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO sde_agent(agent_id, agent_name, level, is_locator, station_name, "
                    + "solar_system_name) VALUES "
                    + "(1, 'A', 1, 0, 'New Caldari 4 - Moon 9 - Prompt Delivery Storage', 'New Caldari'), "
                    + "(2, 'B', 1, 0, '1DQ1-A 14 - Moon 1 - Sanctuary', '1DQ1-A'), "
                    + "(3, 'C', 1, 0, 'Amarr VIII (Oris) - Moon 3 - Academy', 'Amarr'), "
                    + "(4, 'D', 1, 0, NULL, NULL)");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 62");
        }

        MigrationRunner.run(database);

        List<String> names = new ArrayList<>();
        try (Statement statement = database.connection().createStatement();
             ResultSet rs = statement.executeQuery("SELECT station_name FROM sde_agent ORDER BY agent_id")) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        assertEquals(Arrays.asList("New Caldari IV - Moon 9 - Prompt Delivery Storage",
                "1DQ1-A XIV - Moon 1 - Sanctuary", "Amarr VIII (Oris) - Moon 3 - Academy", null), names);
    }

    @Test
    void theTypeOfASavedStationIsAskedForAndTheAssetsHideTheLocationTheyAreGroupedBy() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO location_cache(location_id, name, location_type, cached_at) VALUES "
                    + "(1, 'Jita IV', 'station', '2026-12-01T00:00:00Z'), "
                    + "(2, 'Keepstar', 'structure', '2026-12-01T00:00:00Z'), "
                    + "(3, 'Jita', 'solar_system', '2026-12-01T00:00:00Z')");
            statement.executeUpdate("INSERT INTO table_column_state(panel_key, columns_json) VALUES "
                    + "('assets', '[\"item\",\"location\",\"qty\"]'), "
                    + "('blueprints', '[\"blueprint\",\"location\"]')");
            statement.executeUpdate("ALTER TABLE location_cache DROP COLUMN type_id");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 63");
        }

        MigrationRunner.run(database);

        assertEquals(List.of("1 ", "2 ", "3 2026-12-01T00:00:00Z"), texts(database,
                "SELECT location_id || ' ' || cached_at FROM location_cache ORDER BY location_id"));
        assertEquals(List.of("[\"item\",\"qty\"]", "[\"blueprint\",\"location\"]"), texts(database,
                "SELECT columns_json FROM table_column_state ORDER BY panel_key"));
    }

    @Test
    void aStructureWithoutANameIsNoLongerCalledUnknown() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("ALTER TABLE location_cache DROP COLUMN looked_up_at");
            statement.executeUpdate("INSERT INTO location_cache(location_id, name, location_type, cached_at) VALUES "
                    + "(1035466617946, 'Unknown Structure #1035466617946', 'refused', ''), "
                    + "(1035466617947, 'Unknown Structure #1035466617947', 'unknown', ''), "
                    + "(1035466617948, 'Unknown Structure #1', 'structure', ''), "
                    + "(40009082, 'Unknown Location #40009082', 'unknown', '')");
            statement.executeUpdate("DELETE FROM schema_version WHERE version = 64");
        }

        MigrationRunner.run(database);

        assertEquals(List.of("Unknown Location #40009082", "Private Structure #1035466617946",
                "Private Structure #1035466617947", "Unknown Structure #1"), texts(database,
                "SELECT name FROM location_cache ORDER BY location_id"));
    }

    private static List<String> texts(Database database, String sql) throws SQLException {
        List<String> texts = new ArrayList<>();
        try (Statement statement = database.connection().createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                texts.add(rs.getString(1));
            }
        }
        return texts;
    }

    @Test
    void checksumIgnoresLineEndingsAndByteOrderMark() {
        String unix = "CREATE TABLE t (id INTEGER);\nSELECT 1;\n";

        assertEquals(MigrationRunner.checksum(unix), MigrationRunner.checksum(unix.replace("\n", "\r\n")));
        assertEquals(MigrationRunner.checksum(unix), MigrationRunner.checksum("\uFEFF" + unix));
    }

    @Test
    void editedAppliedMigrationIsReportedWithoutBlockingStartup() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("UPDATE schema_version SET checksum = 'tampered' WHERE version = 1");
        }
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(MigrationRunner.class.getName());
        logger.addHandler(handler);
        try {
            assertDoesNotThrow(() -> MigrationRunner.run(database));
        } finally {
            logger.removeHandler(handler);
        }

        assertTrue(records.stream().anyMatch(record -> record.getLevel() == Level.SEVERE
                && record.getMessage().contains("checksum mismatch")));
    }

    @Test
    void aDatabaseFromANewerVersionIsRefused() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        int newer = MigrationRunner.latestVersion() + 1;
        try (Statement statement = database.connection().createStatement()) {
            statement.executeUpdate("INSERT INTO schema_version(version, applied_at, checksum) VALUES ("
                    + newer + ", '2026-10-26T00:00:00Z', 'future')");
        }

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> MigrationRunner.run(database));

        assertTrue(error.getMessage().contains("newer version of Isolated Tech"), error.getMessage());
        assertTrue(error.getMessage().contains("V" + newer), error.getMessage());
    }

    private static String resource(String path) throws IOException {
        try (InputStream in = MigrationRunner.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int version(String path) {
        String name = Path.of(path).getFileName().toString();
        return Integer.parseInt(name.substring(1, name.indexOf("__")));
    }
}
