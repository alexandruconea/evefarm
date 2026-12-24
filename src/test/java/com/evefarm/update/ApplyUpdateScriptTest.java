package com.evefarm.update;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledOnOs(OS.WINDOWS)
class ApplyUpdateScriptTest {

    @TempDir
    Path temp;

    private Path script() throws IOException {
        Path script = temp.resolve("apply-update.ps1");
        try (InputStream in = ApplyUpdateScriptTest.class.getResourceAsStream("/update/apply-update.ps1")) {
            Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
        }
        return script;
    }

    private int run(Path install, Path staged, Path log) throws Exception {
        return run(install, staged, log, temp);
    }

    private int run(Path install, Path staged, Path log, Path workingDirectory, String... extra) throws Exception {
        Process finished = new ProcessBuilder("cmd.exe", "/c", "exit").start();
        finished.waitFor(10, TimeUnit.SECONDS);
        List<String> command = new ArrayList<>(List.of("powershell.exe", "-NoProfile", "-ExecutionPolicy",
                "Bypass", "-File", script().toString(), "-ProcessId", String.valueOf(finished.pid()),
                "-AppName", "IsolatedTech", "-InstallDir", install.toString(), "-StagedDir", staged.toString(),
                "-LogFile", log.toString(), "-NoLaunch"));
        command.addAll(List.of(extra));
        Process process = UpdateInstaller.windowsPowerShellModules(new ProcessBuilder(command))
                .directory(workingDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the script finished");
        return process.exitValue();
    }

    @Test
    void theNewVersionReplacesTheOldOneWhichIsKeptAside() throws Exception {
        Path install = Files.createDirectories(temp.resolve("IsolatedTech"));
        Files.writeString(install.resolve("version.txt"), "old");
        Path staged = Files.createDirectories(temp.resolve("IsolatedTech.update"));
        Files.writeString(staged.resolve("version.txt"), "new");
        Path log = temp.resolve("updater.log");

        run(install, staged, log);

        assertEquals("new", Files.readString(install.resolve("version.txt")));
        assertEquals("old", Files.readString(temp.resolve("IsolatedTech.old").resolve("version.txt")));
        assertFalse(Files.exists(staged));
        assertTrue(Files.readString(log).contains("installed the new version"));
        assertFalse(Files.exists(temp.resolve("update-failed.txt")));
    }

    @Test
    void theSwapWorksWhenTheScriptStartsInsideTheAppFolder() throws Exception {
        Path install = Files.createDirectories(temp.resolve("IsolatedTech"));
        Files.writeString(install.resolve("version.txt"), "old");
        Path staged = Files.createDirectories(temp.resolve("IsolatedTech.update"));
        Files.writeString(staged.resolve("version.txt"), "new");
        Path log = temp.resolve("updater.log");

        run(install, staged, log, install);

        assertEquals("new", Files.readString(install.resolve("version.txt")),
                "an app started by double-click runs inside its own folder; that must not block the update");
        assertTrue(Files.readString(log).contains("installed the new version"));
    }

    @Test
    void theFilesYouAddedToTheAppFolderSurviveTheUpdate() throws Exception {
        Path install = Files.createDirectories(temp.resolve("IsolatedTech"));
        Files.writeString(install.resolve("version.txt"), "old");
        Files.writeString(install.resolve("IsolatedTech.exe - Shortcut.lnk"), "shortcut");
        Path staged = Files.createDirectories(temp.resolve("IsolatedTech.update"));
        Files.writeString(staged.resolve("version.txt"), "new");

        run(install, staged, temp.resolve("updater.log"));

        assertEquals("new", Files.readString(install.resolve("version.txt")));
        assertEquals("shortcut", Files.readString(install.resolve("IsolatedTech.exe - Shortcut.lnk")));
        assertFalse(Files.exists(temp.resolve("IsolatedTech.old").resolve("IsolatedTech.exe - Shortcut.lnk")));
    }

    @Test
    void anAppFolderOpenInAnotherProgramIsUpdatedFileByFile() throws Exception {
        Path install = Files.createDirectories(temp.resolve("IsolatedTech"));
        Files.writeString(install.resolve("version.txt"), "old");
        Files.createDirectories(install.resolve("app"));
        Files.writeString(install.resolve("app").resolve("evefarm.jar"), "old jar");
        Files.writeString(install.resolve("notes.txt"), "mine");
        Path staged = Files.createDirectories(temp.resolve("IsolatedTech.update"));
        Files.writeString(staged.resolve("version.txt"), "new");
        Files.createDirectories(staged.resolve("app"));
        Files.writeString(staged.resolve("app").resolve("evefarm.jar"), "new jar");
        Path log = temp.resolve("updater.log");
        Process blocker = new ProcessBuilder("cmd.exe", "/c", "ping -n 60 127.0.0.1 > nul")
                .directory(install.toFile()).start();
        try {
            run(install, staged, log, temp, "-MoveAttempts", "2");
        } finally {
            blocker.descendants().forEach(ProcessHandle::destroy);
            blocker.destroy();
            blocker.waitFor(10, TimeUnit.SECONDS);
        }

        assertEquals("new", Files.readString(install.resolve("version.txt")));
        assertEquals("new jar", Files.readString(install.resolve("app").resolve("evefarm.jar")));
        assertEquals("mine", Files.readString(install.resolve("notes.txt")));
        assertEquals("old jar", Files.readString(temp.resolve("IsolatedTech.old").resolve("app")
                .resolve("evefarm.jar")));
        String written = Files.readString(log);
        assertTrue(written.contains("replacing the files inside it"), written);
        assertTrue(written.contains("installed the new version"), written);
        assertFalse(Files.exists(staged));
    }

    private Path releaseZip() throws IOException {
        Path zip = temp.resolve("download").resolve("IsolatedTech-1.4.0-win64.zip");
        Files.createDirectories(zip.getParent());
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String[] entry : new String[][]{{"IsolatedTech/IsolatedTech.exe", "new launcher"},
                    {"IsolatedTech/app/evefarm.jar", "new jar"}, {"IsolatedTech/version.txt", "new"}}) {
                out.putNextEntry(new ZipEntry(entry[0]));
                out.write(entry[1].getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return zip;
    }

    private Path oldInstall() throws IOException {
        Path install = Files.createDirectories(temp.resolve("Program Files").resolve("IsolatedTech"));
        Files.createDirectories(install.resolve("app"));
        Files.writeString(install.resolve("IsolatedTech.exe"), "old launcher");
        Files.writeString(install.resolve("app").resolve("evefarm.jar"), "old jar");
        Files.writeString(install.resolve("version.txt"), "old");
        return install;
    }

    private void runAsAdministratorWould(Path install, Path zip, String scriptSha256, String zipSha256)
            throws Exception {
        runAsAdministratorWould(install, zip, scriptSha256, zipSha256, false);
    }

    private Path powerShell7Modules() throws IOException {
        Path utility = Files.createDirectories(temp.resolve("pwsh7").resolve("Modules")
                .resolve("Microsoft.PowerShell.Utility"));
        Files.writeString(utility.resolve("Microsoft.PowerShell.Utility.psd1"), "@{ ModuleVersion = '7.0.0'; "
                + "GUID = '1da87e53-152b-403e-98dc-74d7b4d63d59'; PowerShellVersion = '7.0'; "
                + "CompatiblePSEditions = @('Core'); CmdletsToExport = @('Get-FileHash') }");
        return utility.getParent();
    }

    private void runAsAdministratorWould(Path install, Path zip, String scriptSha256, String zipSha256,
                                         boolean powerShell7ModulesFirst) throws Exception {
        Process finished = new ProcessBuilder("cmd.exe", "/c", "exit").start();
        finished.waitFor(10, TimeUnit.SECONDS);
        UpdateInstaller.PreparedUpdate update = new UpdateInstaller.PreparedUpdate(install,
                install.resolveSibling("IsolatedTech.update"), zip, zipSha256);
        Path script = temp.resolve("work").resolve("apply-update-as-administrator.ps1");
        Files.createDirectories(script.getParent());
        Files.writeString(script, UpdateInstaller.administratorScript(AppLayout.WINDOWS,
                UpdateInstaller.scriptBytes("apply-update.ps1"), update, temp.resolve("updater.log"), finished.pid()),
                StandardCharsets.UTF_8);
        String command = UpdateInstaller.elevatedCommand(script,
                scriptSha256 == null ? ReleaseSignature.sha256Hex(script) : scriptSha256,
                temp.resolve("update-failed.txt"));
        ProcessBuilder powerShell = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass",
                "-EncodedCommand", UpdateInstaller.encodeCommand(command))
                .directory(temp.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD);
        if (powerShell7ModulesFirst) {
            powerShell.environment().put("PSModulePath", String.join(";",
                    Path.of(System.getProperty("user.home"), "Documents", "PowerShell", "Modules").toString(),
                    powerShell7Modules().toString(), System.getenv().getOrDefault("PSModulePath", "")));
        } else {
            UpdateInstaller.windowsPowerShellModules(powerShell);
        }
        Process process = powerShell.start();
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the script finished");
    }

    @Test
    void theZipIsCheckedEvenWhenPowerShell7ModulesComeFirst() throws Exception {
        Path install = oldInstall();
        Path zip = releaseZip();

        runAsAdministratorWould(install, zip, null, ReleaseSignature.sha256Hex(zip), true);

        assertEquals("new", Files.readString(install.resolve("version.txt")),
                "Get-FileHash can't load from PowerShell 7's modules, so the script must not need it");
        assertFalse(Files.exists(temp.resolve("update-failed.txt")));
    }

    @Test
    void asAdministratorTheSignedZipIsUnpackedIntoPlaceAndTheOldVersionRemoved() throws Exception {
        Path install = oldInstall();
        Files.writeString(install.resolve("IsolatedTech.exe - Shortcut.lnk"), "shortcut");
        Path zip = releaseZip();

        runAsAdministratorWould(install, zip, null, ReleaseSignature.sha256Hex(zip));

        assertEquals("new", Files.readString(install.resolve("version.txt")));
        assertEquals("new jar", Files.readString(install.resolve("app").resolve("evefarm.jar")));
        assertEquals("shortcut", Files.readString(install.resolve("IsolatedTech.exe - Shortcut.lnk")));
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.old")), "the app can't remove it later itself");
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.update")));
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.unpack")));
        assertTrue(Files.readString(temp.resolve("updater.log")).contains("installed the new version"));
        assertFalse(Files.exists(temp.resolve("update-failed.txt")));
    }

    @Test
    void aZipChangedAfterItsSignatureWasCheckedIsNotInstalled() throws Exception {
        Path install = oldInstall();
        Path zip = releaseZip();

        runAsAdministratorWould(install, zip, null, "ab".repeat(32));

        assertEquals("old", Files.readString(install.resolve("version.txt")));
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.unpack")));
        assertFalse(Files.exists(install.resolveSibling("IsolatedTech.update")));
        String reason = UpdateInstaller.takeUpdateFailure(temp.resolve("update-failed.txt")).orElseThrow();
        assertTrue(reason.contains("changed after Isolated Tech checked its signature"), reason);
    }

    @Test
    void aSwapScriptChangedAfterTheAppWroteItIsNotRun() throws Exception {
        Path install = oldInstall();
        Path zip = releaseZip();

        runAsAdministratorWould(install, zip, "00".repeat(32), ReleaseSignature.sha256Hex(zip));

        assertEquals("old", Files.readString(install.resolve("version.txt")));
        assertFalse(Files.exists(temp.resolve("updater.log")), "the swap script never started");
        String reason = UpdateInstaller.takeUpdateFailure(temp.resolve("update-failed.txt")).orElseThrow();
        assertTrue(reason.contains("changed after Isolated Tech wrote it"), reason);
    }

    @Test
    void ifTheNewVersionIsMissingTheOldOneIsLeftAlone() throws Exception {
        Path install = Files.createDirectories(temp.resolve("IsolatedTech"));
        Files.writeString(install.resolve("version.txt"), "old");
        Path log = temp.resolve("updater.log");

        run(install, temp.resolve("missing-staged-folder"), log);

        assertEquals("old", Files.readString(install.resolve("version.txt")));
        assertTrue(Files.readString(log).contains("update failed"));
        String reason = UpdateInstaller.takeUpdateFailure(temp.resolve("update-failed.txt")).orElseThrow();
        assertTrue(reason.contains("missing-staged-folder"), "the app is told why: " + reason);
        assertFalse(Files.exists(temp.resolve("update-failed.txt")), "the reason is shown only once");
    }
}
