package com.evefarm.update;

import com.evefarm.service.BackupRestoreService;
import com.evefarm.util.AppInfo;
import com.evefarm.util.AppPaths;
import com.evefarm.util.Http;
import com.evefarm.util.Platform;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class UpdateInstaller {

    // Once the repository is renamed, GitHub gives the downloads with its new name.
    private static final Pattern OWN_DOWNLOAD = Pattern.compile(
            Pattern.quote(AppInfo.OWNER_PAGE) + "[\\w-][\\w.-]*/releases/download/[^/]+/[^/]+");
    private static final long MAX_DOWNLOAD_BYTES = 1024L * 1024 * 1024;
    private static final long MAX_SIGNATURE_BYTES = 4096;
    private static final Duration SILENCE_LIMIT = Duration.ofSeconds(30);
    private static final String BEFORE_UPDATE_PREFIX = "evefarm-before-update-";
    private static final Pattern BEFORE_UPDATE_BACKUP = Pattern.compile(
            Pattern.quote(BEFORE_UPDATE_PREFIX) + "(\\d+(?:\\.\\d+)*)\\.db");
    private static final int KEEP_BEFORE_UPDATE_BACKUPS = 3;
    // If the menu changes while a window opens, KDE keeps the former icon of an app pinned to the taskbar.
    private static final Duration UNTIL_THE_WINDOW_IS_OPEN = Duration.ofSeconds(10);

    public interface Progress {
        void report(String step, long done, long total);
    }

    public record PreparedUpdate(Path installDir, Path stagedDir, Path archive, String archiveSha256) {
        public PreparedUpdate(Path installDir, Path stagedDir) {
            this(installDir, stagedDir, null, null);
        }

        public boolean needsAdministrator() {
            return archive != null;
        }
    }

    private final BackupRestoreService backupRestoreService;
    private final AppLayout layout;
    private final String publicKey;
    private final Predicate<String> trustedDownload;
    private final Path workDir;
    private final Path backupDir;
    private final Duration silenceLimit;

    public UpdateInstaller(BackupRestoreService backupRestoreService) {
        this(backupRestoreService, AppLayout.current().orElse(AppLayout.WINDOWS), ReleaseSignature.RELEASE_PUBLIC_KEY,
                UpdateInstaller::isOwnDownload, AppPaths.appDataDir().resolve("updates"), AppPaths.backupDir(),
                SILENCE_LIMIT);
    }

    UpdateInstaller(BackupRestoreService backupRestoreService, AppLayout layout, String publicKey,
                    Predicate<String> trustedDownload, Path workDir, Path backupDir, Duration silenceLimit) {
        this.backupRestoreService = backupRestoreService;
        this.layout = layout;
        this.publicKey = publicKey;
        this.trustedDownload = trustedDownload;
        this.workDir = workDir;
        this.backupDir = backupDir;
        this.silenceLimit = silenceLimit;
    }

    public static Optional<Path> installDirectory() {
        String launcher = System.getProperty("jpackage.app-path");
        if (launcher == null || launcher.isBlank()) {
            return Optional.empty();
        }
        return AppLayout.current().flatMap(layout -> layout.installDirectory(Path.of(launcher)));
    }

    public boolean canInstall(Path installDir) {
        return installDir.getParent() != null && (!layout.isLinux() || parentIsWritable(installDir));
    }

    public boolean needsAdministrator(Path installDir) {
        return !layout.isLinux() && !parentIsWritable(installDir);
    }

    private static boolean parentIsWritable(Path installDir) {
        Path parent = installDir.getParent();
        return parent != null && Files.isWritable(parent);
    }

    public PreparedUpdate prepare(ReleaseInfo release, Path installDir, Progress progress) throws IOException {
        return prepare(release, installDir, needsAdministrator(installDir), progress);
    }

    PreparedUpdate prepare(ReleaseInfo release, Path installDir, boolean asAdministrator, Progress progress)
            throws IOException {
        if (release.assetUrl() == null || release.signatureUrl() == null) {
            throw new IOException("Release " + release.version() + " has no signed download for this system.");
        }
        Path downloadDir = workDir.resolve(release.version());
        Files.createDirectories(downloadDir);
        Path archive = downloadDir.resolve(release.assetName());
        Path staged = installDir.resolveSibling(installDir.getFileName() + ".update");
        try {
            download(release.assetUrl(), archive, release.assetSize(), progress);
            String sha256 = checkSignature(release, archive, progress);
            if (!asAdministrator) {
                unpack(archive, staged, progress);
            }
            progress.report("Backing up your data", 0, 0);
            backupRestoreService.backupTo(backupDir.resolve(BEFORE_UPDATE_PREFIX + release.version() + ".db"));
            pruneBeforeUpdateBackups(backupDir, KEEP_BEFORE_UPDATE_BACKUPS);
            if (asAdministrator) {
                return new PreparedUpdate(installDir, staged, archive, sha256);
            }
            Files.deleteIfExists(archive);
            return new PreparedUpdate(installDir, staged);
        } catch (IOException | RuntimeException e) {
            deleteQuietly(archive);
            if (!asAdministrator) {
                deleteQuietly(staged);
            }
            throw e;
        }
    }

    public void discard(PreparedUpdate update) {
        deleteQuietly(update.needsAdministrator() ? update.archive() : update.stagedDir());
    }

    private String checkSignature(ReleaseInfo release, Path archive, Progress progress) throws IOException {
        String signature = downloadSignature(release.signatureUrl(), progress);
        String sha256 = ReleaseSignature.sha256Hex(archive);
        if (!ReleaseSignature.verify(publicKey, release.version(), release.assetName(), sha256, signature)) {
            throw new SecurityException("The downloaded update isn't signed by the Isolated Tech release key - "
                    + "it was not installed.");
        }
        return sha256;
    }

    private void unpack(Path archive, Path staged, Progress progress) throws IOException {
        progress.report("Unpacking", 0, 0);
        deleteRecursively(staged);
        AppArchive.extract(archive, layout.name(), staged);
        if (!layout.isAppFolder(staged)) {
            throw new IOException("The update doesn't contain " + layout.launcher() + " - it was not installed.");
        }
    }

    public boolean launchSwap(PreparedUpdate update) throws IOException {
        Files.createDirectories(workDir);
        Path log = AppPaths.appDataDir().resolve("logs").resolve("updater.log");
        Files.createDirectories(log.getParent());
        long processId = ProcessHandle.current().pid();
        if (layout.isLinux()) {
            Path script = workDir.resolve("apply-update.sh");
            Files.write(script, new String(scriptBytes("apply-update.sh"), StandardCharsets.UTF_8)
                    .replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8));
            swapProcess(layout, script, workDir, update, log, processId).start();
            return true;
        }
        if (!update.needsAdministrator()) {
            Path script = workDir.resolve("apply-update.ps1");
            Files.write(script, scriptBytes("apply-update.ps1"));
            swapProcess(layout, script, workDir, update, log, processId).start();
            return true;
        }
        Path script = workDir.resolve("apply-update-as-administrator.ps1");
        byte[] swap = administratorScript(layout, scriptBytes("apply-update.ps1"), update, log, processId)
                .getBytes(StandardCharsets.UTF_8);
        Files.write(script, swap);
        Path elevate = workDir.resolve("elevate-update.ps1");
        Files.write(elevate, scriptBytes("elevate-update.ps1"));
        Path result = workDir.resolve("elevation.txt");
        Files.deleteIfExists(result);
        String command = elevatedCommand(script, ReleaseSignature.sha256Hex(swap),
                log.resolveSibling("update-failed.txt"));
        Process asking = elevateProcess(layout, elevate, workDir, update, encodeCommand(command), log, result,
                processId).start();
        boolean allowed = awaitElevation(asking, result);
        if (!allowed) {
            Files.deleteIfExists(update.archive());
        }
        return allowed;
    }

    static byte[] scriptBytes(String name) throws IOException {
        try (InputStream in = UpdateInstaller.class.getResourceAsStream("/update/" + name)) {
            if (in == null) {
                throw new IOException("The update script is missing from this build.");
            }
            return in.readAllBytes();
        }
    }

    static String administratorScript(AppLayout layout, byte[] swapScript, PreparedUpdate update, Path log,
                                      long processId) {
        return "& {\r\n" + new String(swapScript, StandardCharsets.UTF_8) + "\r\n}"
                + " -ProcessId " + processId
                + " -AppName " + layout.name()
                + " -InstallDir " + quoted(update.installDir())
                + " -StagedDir " + quoted(update.stagedDir())
                + " -LogFile " + quoted(log)
                + " -ArchivePath " + quoted(update.archive())
                + " -ArchiveSha256 " + quoted(update.archiveSha256())
                + " -NoLaunch\r\n";
    }

    static String elevatedCommand(Path script, String scriptSha256, Path failureFile) {
        return String.join("\n",
                "try {",
                "  $b = [IO.File]::ReadAllBytes(" + quoted(script) + ")",
                "  $h = [BitConverter]::ToString([Security.Cryptography.SHA256]::Create().ComputeHash($b))",
                "  if ($h.Replace('-', '') -ne '" + scriptSha256 + "') {",
                "    throw 'the update script was changed after Isolated Tech wrote it'",
                "  }",
                "} catch {",
                "  Set-Content -LiteralPath " + quoted(failureFile) + " -Value $_.Exception.Message -Encoding UTF8",
                "  exit 1",
                "}",
                "& ([scriptblock]::Create([Text.Encoding]::UTF8.GetString($b)))");
    }

    static String encodeCommand(String command) {
        return Base64.getEncoder().encodeToString(command.getBytes(StandardCharsets.UTF_16LE));
    }

    static String quoted(Object value) {
        StringBuilder out = new StringBuilder("'");
        for (char c : value.toString().toCharArray()) {
            out.append(c);
            if (c == 0x27 || (c >= 0x2018 && c <= 0x201B)) {
                out.append(c);
            }
        }
        return out.append('\'').toString();
    }

    static ProcessBuilder elevateProcess(AppLayout layout, Path script, Path workingDirectory, PreparedUpdate update,
                                         String encodedCommand, Path log, Path result, long processId) {
        return windowsPowerShellModules(new ProcessBuilder(AppPaths.powerShell(), "-NoProfile", "-ExecutionPolicy",
                "Bypass", "-WindowStyle", "Hidden", "-File", script.toString(),
                "-ProcessId", String.valueOf(processId),
                "-AppName", layout.name(),
                "-InstallDir", update.installDir().toString(),
                "-SwapCommand", encodedCommand,
                "-LogFile", log.toString(),
                "-ResultFile", result.toString())
                .directory(workingDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD));
    }

    static ProcessBuilder windowsPowerShellModules(ProcessBuilder powerShell) {
        powerShell.environment().remove("PSModulePath");
        return powerShell;
    }

    static boolean awaitElevation(Process asking, Path result) throws IOException {
        while (true) {
            boolean finished = !asking.isAlive();
            Optional<String> answer = readAnswer(result);
            if (answer.isPresent()) {
                return answer.get().equals("allowed");
            }
            if (finished) {
                throw new IOException("Windows couldn't be asked to allow the update.");
            }
            try {
                asking.waitFor(200, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while waiting for Windows to allow the update", e);
            }
        }
    }

    private static Optional<String> readAnswer(Path result) {
        try {
            String text = Files.readString(result, StandardCharsets.US_ASCII).strip();
            return text.equals("allowed") || text.equals("declined") ? Optional.of(text) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    static ProcessBuilder swapProcess(AppLayout layout, Path script, Path workingDirectory, PreparedUpdate update,
                                      Path log, long processId) {
        List<String> command = layout.isLinux()
                ? List.of("/bin/sh", script.toString(), String.valueOf(processId), update.installDir().toString(),
                update.stagedDir().toString(), log.toString(), layout.name())
                : List.of(AppPaths.powerShell(), "-NoProfile", "-ExecutionPolicy", "Bypass",
                "-WindowStyle", "Hidden", "-File", script.toString(),
                "-ProcessId", String.valueOf(processId),
                "-AppName", layout.name(),
                "-InstallDir", update.installDir().toString(),
                "-StagedDir", update.stagedDir().toString(),
                "-LogFile", log.toString());
        ProcessBuilder swap = new ProcessBuilder(command)
                .directory(workingDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD);
        if (layout.isLinux()) {
            swap.redirectInput(ProcessBuilder.Redirect.from(new File("/dev/null")));
            return swap;
        }
        return windowsPowerShellModules(swap);
    }

    public static Optional<String> takeUpdateFailure() {
        return takeUpdateFailure(AppPaths.appDataDir().resolve("logs").resolve("update-failed.txt"));
    }

    static Optional<String> takeUpdateFailure(Path failureFile) {
        try {
            if (!Files.isRegularFile(failureFile)) {
                return Optional.empty();
            }
            String reason = Files.readString(failureFile, StandardCharsets.UTF_8).replace("\uFEFF", "").strip();
            Files.deleteIfExists(failureFile);
            if (reason.length() > 300) {
                reason = reason.substring(0, 300) + "...";
            }
            return Optional.of(reason.isEmpty() ? "unknown" : reason);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public static void cleanUpAfterUpdate() {
        installDirectory().ifPresent(installDir -> {
            deleteQuietly(installDir.resolveSibling(installDir.getFileName() + ".old"));
            deleteQuietly(installDir.resolveSibling(installDir.getFileName() + ".update"));
        });
        deleteQuietly(AppPaths.appDataDir().resolve("updates"));
        pruneBeforeUpdateBackups(AppPaths.backupDir(), KEEP_BEFORE_UPDATE_BACKUPS);
        if (Platform.isLinux() && installDirectory().isPresent()) {
            takeTheNewNameInTheMenu(Path.of(System.getProperty("jpackage.app-path")));
        }
    }

    private static void takeTheNewNameInTheMenu(Path launcher) {
        try {
            Thread.sleep(UNTIL_THE_WINDOW_IS_OPEN);
            LinuxMenuEntry.takeTheNewName(LinuxMenuEntry.file(), launcher);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void download(String url, Path target, long expectedSize, Progress progress) throws IOException {
        get(url, HttpResponse.BodyHandlers.ofFile(target, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING), soFar -> {
            if (soFar > MAX_DOWNLOAD_BYTES || (expectedSize > 0 && soFar > expectedSize)) {
                throw new IOException("The download is larger than the release says - stopped.");
            }
            progress.report("Downloading", soFar, expectedSize);
        });
    }

    private String downloadSignature(String url, Progress progress) throws IOException {
        return get(url, HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.US_ASCII), MAX_SIGNATURE_BYTES),
                soFar -> progress.report("Checking the signature", 0, 0)).trim();
    }

    private <T> T get(String url, HttpResponse.BodyHandler<T> body, Http.Received received) throws IOException {
        if (!trustedDownload.test(url)) {
            throw new IOException("Refusing to download an update from " + url);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", AppInfo.userAgent())
                .GET()
                .build();
        try {
            HttpResponse<T> response = Http.FOLLOWING_REDIRECTS.send(request, answer -> answer.statusCode() / 100 == 2
                    ? body.apply(answer) : HttpResponse.BodySubscribers.replacing(null), silenceLimit, received);
            if (response.statusCode() / 100 != 2) {
                throw new IOException("Download failed: HTTP " + response.statusCode());
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading the update", e);
        }
    }

    static boolean isOwnDownload(String url) {
        return OWN_DOWNLOAD.matcher(url).matches();
    }

    static void pruneBeforeUpdateBackups(Path directory, int keep) {
        Map<Path, String> versions = new HashMap<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, BEFORE_UPDATE_PREFIX + "*.db")) {
            for (Path file : files) {
                Matcher name = BEFORE_UPDATE_BACKUP.matcher(file.getFileName().toString());
                if (name.matches()) {
                    versions.put(file, name.group(1));
                }
            }
        } catch (IOException e) {
            return;
        }
        versions.keySet().stream()
                .sorted((a, b) -> AppInfo.compareVersions(versions.get(b), versions.get(a)))
                .skip(keep)
                .forEach(UpdateInstaller::deleteQuietly);
    }

    static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.delete(path);
                } catch (AccessDeniedException e) {
                    if (!path.toFile().setWritable(true)) {
                        throw e;
                    }
                    Files.delete(path);
                }
            }
        }
    }

    private static void deleteQuietly(Path dir) {
        try {
            deleteRecursively(dir);
        } catch (IOException | UncheckedIOException ignored) {
        }
    }
}
