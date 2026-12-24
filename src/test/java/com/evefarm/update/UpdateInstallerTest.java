package com.evefarm.update;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.service.BackupRestoreService;
import com.evefarm.util.AppPaths;
import com.evefarm.util.Platform;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateInstallerTest {

    private static final String VERSION = "1.4.0";
    private static final String ZIP_NAME = "IsolatedTech-1.4.0-win64.zip";

    @TempDir
    Path temp;

    private HttpServer server;
    private final CountDownLatch testOver = new CountDownLatch(1);
    private final Map<String, byte[]> served = new HashMap<>();
    private String privateKey;
    private String publicKey;
    private BackupRestoreService backups;

    @BeforeEach
    void setUp() throws Exception {
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        privateKey = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        publicKey = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());

        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        backups = new BackupRestoreService(database, new SettingsDao(database), () -> null);

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] bytes = served.get(exchange.getRequestURI().getPath());
            if (bytes == null) {
                exchange.sendResponseHeaders(404, -1);
            } else {
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        testOver.countDown();
        server.stop(0);
    }

    private String base() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/repo/releases/download/";
    }

    private UpdateInstaller installer() {
        return installer(AppLayout.WINDOWS);
    }

    private UpdateInstaller installer(AppLayout layout) {
        return installer(layout, Duration.ofSeconds(20));
    }

    private UpdateInstaller installer(AppLayout layout, Duration silenceLimit) {
        return new UpdateInstaller(backups, layout, publicKey, url -> url.startsWith(base()), temp.resolve("work"),
                temp.resolve("backups"), silenceLimit);
    }

    private void assertNothingWasLeftBehind(Path install) throws IOException {
        assertFalse(Files.exists(temp.resolve("work").resolve(VERSION).resolve(ZIP_NAME)), "the downloaded archive");
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.update")), "the unpacked update");
        assertEquals("old launcher", Files.readString(install.resolve("IsolatedTech.exe")));
    }

    private Path appZip(Map<String, String> entries) throws IOException {
        Path zip = temp.resolve("build").resolve(ZIP_NAME);
        Files.createDirectories(zip.getParent());
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return zip;
    }

    private Path installedOldVersion() throws IOException {
        Path install = temp.resolve("games").resolve("IsolatedTech");
        Files.createDirectories(install.resolve("app"));
        Files.writeString(install.resolve("IsolatedTech.exe"), "old launcher");
        Files.writeString(install.resolve("app").resolve("evefarm.jar"), "old jar");
        return install;
    }

    private ReleaseInfo publish(Path zip, String signature) throws IOException {
        byte[] zipBytes = Files.readAllBytes(zip);
        served.put("/repo/releases/download/v1.4.0/" + ZIP_NAME, zipBytes);
        served.put("/repo/releases/download/v1.4.0/" + ZIP_NAME + ".sig", signature.getBytes(StandardCharsets.US_ASCII));
        return new ReleaseInfo(VERSION, "", "https://x", ZIP_NAME,
                base() + "v1.4.0/" + ZIP_NAME, zipBytes.length, base() + "v1.4.0/" + ZIP_NAME + ".sig");
    }

    private static final Map<String, String> NEW_APP = Map.of(
            "IsolatedTech/IsolatedTech.exe", "new launcher",
            "IsolatedTech/app/evefarm.jar", "new jar",
            "IsolatedTech/runtime/release", "JAVA_VERSION=\"25\"");

    @Test
    void aSignedReleaseIsStagedNextToTheInstallAndTheDataIsBackedUp() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        Path install = installedOldVersion();

        UpdateInstaller.PreparedUpdate update = installer().prepare(release, install, (step, done, total) -> {
        });

        assertEquals(install.resolveSibling("IsolatedTech.update"), update.stagedDir());
        assertEquals("new launcher", Files.readString(update.stagedDir().resolve("IsolatedTech.exe")));
        assertEquals("new jar", Files.readString(update.stagedDir().resolve("app").resolve("evefarm.jar")));
        assertEquals("old launcher", Files.readString(install.resolve("IsolatedTech.exe")),
                "the running copy is untouched");
        assertTrue(Files.exists(temp.resolve("backups").resolve("evefarm-before-update-1.4.0.db")));
    }

    @Test
    @Timeout(20)
    void aDownloadThatStopsHalfwayFailsInsteadOfWaitingForever() throws Exception {
        ReleaseInfo release = publish(appZip(NEW_APP), "signature");
        server.createContext("/repo/releases/download/v1.4.0/" + ZIP_NAME, exchange -> {
            exchange.sendResponseHeaders(200, release.assetSize());
            exchange.getResponseBody().write(new byte[100]);
            exchange.getResponseBody().flush();
            try {
                testOver.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        Path install = installedOldVersion();

        assertThrows(HttpTimeoutException.class, () -> installer(AppLayout.WINDOWS, Duration.ofMillis(800))
                .prepare(release, install, (step, done, total) -> {
                }));

        assertNothingWasLeftBehind(install);
    }

    @Test
    void anUpdateCancelledAtAnyStepLeavesNothingBehind() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        Path install = installedOldVersion();

        for (String cancelledAt : List.of("Downloading", "Checking the signature", "Unpacking",
                "Backing up your data")) {
            List<String> steps = new ArrayList<>();
            assertThrows(CancellationException.class, () -> installer().prepare(release, install,
                    (step, done, total) -> {
                        steps.add(step);
                        if (step.equals(cancelledAt)) {
                            throw new CancellationException();
                        }
                    }), cancelledAt);

            assertEquals(cancelledAt, steps.getLast());
            assertNothingWasLeftBehind(install);
        }
        assertFalse(Files.exists(temp.resolve("backups").resolve("evefarm-before-update-1.4.0.db")));
    }

    @Test
    void anUpdateCancelledAfterItWasPreparedIsRemoved() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        Path install = installedOldVersion();
        UpdateInstaller installer = installer();

        for (boolean asAdministrator : new boolean[]{false, true}) {
            installer.discard(installer.prepare(release, install, asAdministrator, (step, done, total) -> {
            }));

            assertNothingWasLeftBehind(install);
        }
    }

    @Test
    void aDownloadLargerThanTheReleaseSaysIsRefused() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo signed = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        ReleaseInfo smaller = new ReleaseInfo(VERSION, "", "", ZIP_NAME, signed.assetUrl(), signed.assetSize() - 1,
                signed.signatureUrl());
        Path install = installedOldVersion();

        IOException error = assertThrows(IOException.class,
                () -> installer().prepare(smaller, install, (step, done, total) -> {
                }));

        assertTrue(error.getMessage().contains("larger than the release says"), error.getMessage());
        assertNothingWasLeftBehind(install);
    }

    @Test
    void aMissingDownloadIsReportedWithItsStatus() throws Exception {
        ReleaseInfo release = publish(appZip(NEW_APP), "signature");
        served.clear();
        Path install = installedOldVersion();

        IOException error = assertThrows(IOException.class,
                () -> installer().prepare(release, install, (step, done, total) -> {
                }));

        assertEquals("Download failed: HTTP 404", error.getMessage());
        assertNothingWasLeftBehind(install);
    }

    @Test
    void anInstallOnlyAnAdministratorCanChangeKeepsTheSignedZipForTheSwap() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        Path install = installedOldVersion();

        UpdateInstaller.PreparedUpdate update = installer().prepare(release, install, true, (step, done, total) -> {
        });

        assertTrue(update.needsAdministrator());
        assertEquals(install.resolveSibling("IsolatedTech.update"), update.stagedDir());
        assertFalse(Files.exists(update.stagedDir()), "only the administrator's swap may write next to the install");
        assertEquals(ReleaseSignature.sha256Hex(zip), update.archiveSha256());
        assertEquals(ReleaseSignature.sha256Hex(zip), ReleaseSignature.sha256Hex(update.archive()));
        assertTrue(Files.exists(temp.resolve("backups").resolve("evefarm-before-update-1.4.0.db")));
    }

    @Test
    void onWindowsAnyInstallCanBeUpdatedButOnLinuxOnlyAWritableOne() throws Exception {
        Path install = installedOldVersion();

        assertTrue(installer(AppLayout.WINDOWS).canInstall(install));
        assertFalse(installer(AppLayout.WINDOWS).needsAdministrator(install));
        assertFalse(installer(AppLayout.LINUX).needsAdministrator(install));
        assertFalse(installer(AppLayout.WINDOWS).canInstall(install.getRoot()));
    }

    @Test
    void pathsAreQuotedForPowerShellWithEveryKindOfSingleQuoteDoubled() {
        assertEquals("'C:\\Program Files\\IsolatedTech'",
                UpdateInstaller.quoted(Path.of("C:\\Program Files\\IsolatedTech")));
        assertEquals("'C:\\Users\\Alex''s PC'", UpdateInstaller.quoted("C:\\Users\\Alex's PC"));
        assertEquals("'D:\\Ana\u2019\u2019s'", UpdateInstaller.quoted("D:\\Ana\u2019s"));
    }

    @Test
    void theAdministratorsSwapGetsItsCommandThroughTheScriptThatAsksWindows() {
        Path install = temp.resolve("Program Files").resolve("IsolatedTech");
        Path script = temp.resolve("work").resolve("elevate-update.ps1");
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(install,
                install.resolveSibling("IsolatedTech.update"), temp.resolve("work").resolve("update.zip"), "ab");
        Path log = temp.resolve("updater.log");
        Path result = temp.resolve("work").resolve("elevation.txt");

        ProcessBuilder asking = UpdateInstaller.elevateProcess(AppLayout.WINDOWS, script, script.getParent(), update,
                "QUJD", log, result, 42);

        List<String> command = asking.command();
        assertEquals(AppPaths.powerShell(), command.getFirst());
        assertEquals(script.toString(), command.get(command.indexOf("-File") + 1));
        assertEquals("QUJD", command.get(command.indexOf("-SwapCommand") + 1));
        assertEquals(result.toString(), command.get(command.indexOf("-ResultFile") + 1));
        assertEquals(install.toString(), command.get(command.indexOf("-InstallDir") + 1));
        assertEquals("IsolatedTech", command.get(command.indexOf("-AppName") + 1));
        assertEquals(script.getParent().toFile(), asking.directory());
    }

    @Test
    void theUpdatesPowerShellUsesOnlyWindowsPowerShellsOwnModules() {
        Path install = temp.resolve("Program Files").resolve("IsolatedTech");
        Path script = temp.resolve("work").resolve("apply-update.ps1");
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(install,
                install.resolveSibling("IsolatedTech.update"), temp.resolve("work").resolve("update.zip"), "ab");

        ProcessBuilder asking = UpdateInstaller.elevateProcess(AppLayout.WINDOWS, script, script.getParent(), update,
                "QUJD", temp.resolve("updater.log"), temp.resolve("elevation.txt"), 42);
        ProcessBuilder swap = UpdateInstaller.swapProcess(AppLayout.WINDOWS, script, script.getParent(), update,
                temp.resolve("updater.log"), 42);

        assertFalse(asking.environment().containsKey("PSModulePath"),
                "PowerShell 7's modules, inherited from a pwsh terminal, break Windows PowerShell");
        assertFalse(swap.environment().containsKey("PSModulePath"));
    }

    @Test
    void theCommandWindowsRunsAsAdministratorStaysShortEvenForLongPaths() {
        Path home = Path.of("C:\\Users\\" + "a".repeat(40) + "\\.evefarm");
        String command = UpdateInstaller.elevatedCommand(
                home.resolve("updates").resolve("apply-update-as-administrator.ps1"), "ab".repeat(32),
                home.resolve("logs").resolve("update-failed.txt"));

        assertTrue(UpdateInstaller.encodeCommand(command).length() < 2048,
                "ShellExecute may cut longer command lines: " + UpdateInstaller.encodeCommand(command).length());
    }

    @Test
    void theAdministratorsScriptRunsTheSwapWithTheUpdateItWasWrittenFor() {
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(
                Path.of("C:\\Program Files\\IsolatedTech"), Path.of("C:\\Program Files\\IsolatedTech.update"),
                Path.of("C:\\Users\\Alex\\update.zip"), "ab");

        String script = UpdateInstaller.administratorScript(AppLayout.WINDOWS,
                "param($ProcessId)".getBytes(StandardCharsets.UTF_8), update, Path.of("C:\\logs\\updater.log"), 42);

        assertTrue(script.startsWith("& {\r\nparam($ProcessId)\r\n}"), script);
        assertTrue(script.contains(" -ProcessId 42 -AppName IsolatedTech"
                + " -InstallDir 'C:\\Program Files\\IsolatedTech'"
                + " -StagedDir 'C:\\Program Files\\IsolatedTech.update' -LogFile 'C:\\logs\\updater.log'"
                + " -ArchivePath 'C:\\Users\\Alex\\update.zip' -ArchiveSha256 'ab' -NoLaunch"), script);
    }

    @Test
    void theAnswerFromWindowsIsReadOnceTheScriptWritesIt() throws Exception {
        Path result = temp.resolve("elevation.txt");
        Thread answer = new Thread(() -> {
            try {
                Thread.sleep(300);
                Files.writeString(result, "allowed\r\n");
            } catch (Exception ignored) {
            }
        });
        answer.start();

        assertTrue(UpdateInstaller.awaitElevation(new FakeProcess(true), result));
        answer.join();

        Files.writeString(result, "declined\r\n");
        assertFalse(UpdateInstaller.awaitElevation(new FakeProcess(false), result));
    }

    @Test
    void aScriptThatEndsWithoutAnAnswerIsAnError() {
        Path result = temp.resolve("elevation.txt");

        IOException error = assertThrows(IOException.class,
                () -> UpdateInstaller.awaitElevation(new FakeProcess(false), result));
        assertTrue(error.getMessage().contains("Windows"), error.getMessage());
    }

    private static final class FakeProcess extends Process {
        private final boolean running;

        FakeProcess(boolean running) {
            this.running = running;
        }

        @Override
        public OutputStream getOutputStream() {
            return OutputStream.nullOutputStream();
        }

        @Override
        public InputStream getInputStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public InputStream getErrorStream() {
            return InputStream.nullInputStream();
        }

        @Override
        public int waitFor() {
            return 0;
        }

        @Override
        public int exitValue() {
            if (running) {
                throw new IllegalThreadStateException("still running");
            }
            return 0;
        }

        @Override
        public void destroy() {
        }
    }

    @Test
    void aZipThatDoesNotMatchItsSignatureIsRejectedBeforeUnpacking() throws Exception {
        Path zip = appZip(NEW_APP);
        String signature = ReleaseSignature.sign(privateKey, VERSION, zip);
        Path tampered = appZip(Map.of("IsolatedTech/IsolatedTech.exe", "malware", "IsolatedTech/app/evefarm.jar", "x"));
        ReleaseInfo release = publish(tampered, signature);
        Path install = installedOldVersion();

        assertThrows(SecurityException.class, () -> installer().prepare(release, install, (s, d, t) -> {
        }));
        assertNothingWasLeftBehind(install);
    }

    @Test
    void aDownloadFromAnywhereElseIsRefused() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        ReleaseInfo elsewhere = new ReleaseInfo(VERSION, "", "", ZIP_NAME, "https://evil.example/" + ZIP_NAME,
                release.assetSize(), release.signatureUrl());

        IOException error = assertThrows(IOException.class,
                () -> installer().prepare(elsewhere, installedOldVersion(), (s, d, t) -> {
                }));
        assertTrue(error.getMessage().startsWith("Refusing"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"evefarm", "isolated-tech", "Isolated.Tech_2"})
    void downloadsAreStillTrustedAfterTheRepositoryIsRenamed(String repository) {
        assertTrue(UpdateInstaller.isOwnDownload(
                "https://github.com/alexandruconea/" + repository + "/releases/download/v1.4.0/" + ZIP_NAME));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://github.com/someone/evefarm/releases/download/v1.4.0/" + ZIP_NAME,
            "https://github.com/alexandruconea-2/evefarm/releases/download/v1.4.0/" + ZIP_NAME,
            "https://github.com/alexandruconea/../someone/releases/download/v1.4.0/" + ZIP_NAME,
            "https://github.com/alexandruconea/evefarm/releases/download/../../../someone/evefarm/" + ZIP_NAME,
            "https://github.com/alexandruconea/evefarm/raw/main/" + ZIP_NAME,
            "https://github.com.evil.example/alexandruconea/evefarm/releases/download/v1.4.0/" + ZIP_NAME,
            "https://github.com@evil.example/alexandruconea/evefarm/releases/download/v1.4.0/" + ZIP_NAME,
            "http://github.com/alexandruconea/evefarm/releases/download/v1.4.0/" + ZIP_NAME})
    void onlyReleasesOfTheSameOwnerAreTrusted(String url) {
        assertFalse(UpdateInstaller.isOwnDownload(url));
    }

    @Test
    void entriesThatEscapeTheFolderAreRejected() throws Exception {
        Path zip = appZip(Map.of("IsolatedTech/IsolatedTech.exe", "x", "IsolatedTech/../../evil.txt", "boom"));

        assertThrows(IOException.class, () -> AppArchive.extract(zip, AppLayout.NAME, temp.resolve("out")));
        assertFalse(Files.exists(temp.resolve("evil.txt")));
    }

    @Test
    void extractionStopsWhenExpandedContentExceedsTheLimit() throws Exception {
        Path zip = appZip(Map.of("IsolatedTech/app/evefarm.jar", "content larger than the test limit"));

        IOException error = assertThrows(IOException.class,
                () -> AppArchive.extractZip(zip, AppLayout.NAME, temp.resolve("limited"), 8, 10));

        assertTrue(error.getMessage().contains("too large"));
    }

    @Test
    void extractionStopsWhenTheArchiveContainsTooManyEntries() throws Exception {
        Path zip = appZip(Map.of(
                "IsolatedTech/one.txt", "1",
                "IsolatedTech/two.txt", "2"));

        IOException error = assertThrows(IOException.class,
                () -> AppArchive.extractZip(zip, AppLayout.NAME, temp.resolve("many"), 1024, 1));

        assertTrue(error.getMessage().contains("too many files"));
    }

    @Test
    void aFolderWithReadOnlyFilesIsDeletedCompletely() throws Exception {
        Path install = installedOldVersion();
        assertTrue(install.resolve("IsolatedTech.exe").toFile().setReadOnly());

        UpdateInstaller.deleteRecursively(install);

        assertFalse(Files.exists(install), "jpackage marks IsolatedTech.exe read-only; it must not block the cleanup");
    }

    @Test
    void onlyTheBackupsOfTheLastThreeUpdatesAreKept() throws Exception {
        Path backupDir = Files.createDirectories(temp.resolve("backups"));
        for (String name : new String[]{"evefarm-before-update-1.0.3.db", "evefarm-before-update-1.0.9.db",
                "evefarm-before-update-1.0.10.db", "evefarm-before-update-1.0.19.db",
                "evefarm-before-update-1.0.20.db", "evefarm-auto-2026-10-01_1012.db", "my-copy.db"}) {
            Files.writeString(backupDir.resolve(name), "data");
        }

        UpdateInstaller.pruneBeforeUpdateBackups(backupDir, 3);

        try (var files = Files.list(backupDir)) {
            assertEquals(List.of("evefarm-auto-2026-10-01_1012.db", "evefarm-before-update-1.0.10.db",
                            "evefarm-before-update-1.0.19.db", "evefarm-before-update-1.0.20.db", "my-copy.db"),
                    files.map(file -> file.getFileName().toString()).sorted().toList());
        }
    }

    @Test
    void theSwapScriptDoesNotRunInsideTheFolderItReplaces() throws Exception {
        Path install = installedOldVersion();
        Path script = temp.resolve("work").resolve("apply-update.ps1");
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(install,
                install.resolveSibling("IsolatedTech.update"));

        ProcessBuilder swap = UpdateInstaller.swapProcess(AppLayout.WINDOWS, script, script.getParent(), update,
                temp.resolve("updater.log"), 42);

        assertEquals(AppPaths.powerShell(), swap.command().getFirst());
        assertEquals("IsolatedTech", swap.command().get(swap.command().indexOf("-AppName") + 1));
        assertEquals(script.getParent().toFile(), swap.directory());
        assertFalse(swap.directory().toPath().startsWith(install));
    }

    @Test
    void onLinuxTheSwapIsAShellScriptWithThePathsAsArguments() {
        Path install = temp.resolve("apps").resolve("IsolatedTech");
        Path script = temp.resolve("work").resolve("apply-update.sh");
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(install,
                install.resolveSibling("IsolatedTech.update"));
        Path log = temp.resolve("updater.log");

        ProcessBuilder swap = UpdateInstaller.swapProcess(AppLayout.LINUX, script, script.getParent(), update, log, 42);

        assertEquals(List.of("/bin/sh", script.toString(), "42", install.toString(),
                install.resolveSibling("IsolatedTech.update").toString(), log.toString(), "IsolatedTech"),
                swap.command());
        assertEquals(script.getParent().toFile(), swap.directory());
    }

    @Test
    void anAppFolderNeedsTheLauncherAndTheJar() throws Exception {
        Path install = installedOldVersion();
        assertTrue(AppLayout.WINDOWS.isAppFolder(install));
        assertFalse(AppLayout.LINUX.isAppFolder(install));
        Files.delete(install.resolve("app").resolve("evefarm.jar"));
        assertFalse(AppLayout.WINDOWS.isAppFolder(install));
    }

    @Test
    void theLinuxLauncherSitsInBinSoTheAppFolderIsTwoLevelsUp() throws Exception {
        Path install = Files.createDirectories(temp.resolve("apps").resolve("IsolatedTech"));
        Files.createDirectories(install.resolve("bin"));
        Files.createDirectories(install.resolve("lib").resolve("app"));
        Files.writeString(install.resolve("bin").resolve("IsolatedTech"), "launcher");
        Files.writeString(install.resolve("lib").resolve("app").resolve("evefarm.jar"), "jar");

        assertEquals(Optional.of(install),
                AppLayout.LINUX.installDirectory(install.resolve("bin").resolve("IsolatedTech")));
        assertEquals(Optional.empty(),
                AppLayout.WINDOWS.installDirectory(install.resolve("bin").resolve("IsolatedTech")));
    }

    @Test
    void aSignedLinuxReleaseIsStagedFromItsTarGz() throws Exception {
        Path archive = temp.resolve("build").resolve("IsolatedTech-1.4.0-linux-x64.tar.gz");
        Files.createDirectories(archive.getParent());
        Files.write(archive, TarFixture.tarGz(
                TarFixture.directory("IsolatedTech/"),
                TarFixture.file("IsolatedTech/bin/IsolatedTech", "new launcher", 0755),
                TarFixture.file("IsolatedTech/lib/app/evefarm.jar", "new jar", 0644)));
        String name = archive.getFileName().toString();
        byte[] bytes = Files.readAllBytes(archive);
        served.put("/repo/releases/download/v1.4.0/" + name, bytes);
        served.put("/repo/releases/download/v1.4.0/" + name + ".sig",
                ReleaseSignature.sign(privateKey, VERSION, archive).getBytes(StandardCharsets.US_ASCII));
        ReleaseInfo release = new ReleaseInfo(VERSION, "", "https://x", name, base() + "v1.4.0/" + name,
                bytes.length, base() + "v1.4.0/" + name + ".sig");
        Path install = Files.createDirectories(temp.resolve("apps").resolve("IsolatedTech"));

        UpdateInstaller.PreparedUpdate update = installer(AppLayout.LINUX).prepare(release, install, (s, d, t) -> {
        });

        assertEquals("new launcher", Files.readString(update.stagedDir().resolve("bin").resolve("IsolatedTech")));
        assertEquals("new jar", Files.readString(update.stagedDir().resolve("lib/app/evefarm.jar")));
    }

    @Test
    void aCopyInstalledUnderTheFormerNameTakesOnlyThePackageWithThatName() throws Exception {
        AppLayout former = new AppLayout(Platform.WINDOWS, AppLayout.FORMER_NAME);
        Path install = installedOldVersion();
        Path formerZip = appZip(Map.of("EVEFarm/EVEFarm.exe", "new launcher", "EVEFarm/app/evefarm.jar", "new jar"));
        ReleaseInfo release = publish(formerZip, ReleaseSignature.sign(privateKey, VERSION, formerZip));

        UpdateInstaller.PreparedUpdate update = installer(former).prepare(release, install, (s, d, t) -> {
        });

        assertEquals("new launcher", Files.readString(update.stagedDir().resolve("EVEFarm.exe")));
        assertThrows(IOException.class, () -> installer().prepare(release, install, (s, d, t) -> {
        }));
        Path newZip = appZip(NEW_APP);
        ReleaseInfo renamed = publish(newZip, ReleaseSignature.sign(privateKey, VERSION, newZip));
        assertThrows(IOException.class, () -> installer(former).prepare(renamed, install, (s, d, t) -> {
        }));
    }

    @Test
    void aWindowsZipIsNotAcceptedAsALinuxUpdate() throws Exception {
        Path zip = appZip(NEW_APP);
        ReleaseInfo release = publish(zip, ReleaseSignature.sign(privateKey, VERSION, zip));
        Path install = installedOldVersion();

        IOException error = assertThrows(IOException.class,
                () -> installer(AppLayout.LINUX).prepare(release, install, (s, d, t) -> {
                }));

        assertTrue(error.getMessage().contains("bin/IsolatedTech"));
        assertNothingWasLeftBehind(install);
    }
}
