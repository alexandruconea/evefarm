package com.evefarm.update;

import com.evefarm.service.BackupRestoreService;
import com.evefarm.util.AppInfo;
import com.evefarm.util.AppPaths;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class UpdateInstaller {

    public static final String TRUSTED_DOWNLOAD_PREFIX =
            "https://github.com/" + AppInfo.REPOSITORY + "/releases/download/";
    private static final long MAX_DOWNLOAD_BYTES = 1024L * 1024 * 1024;
    private static final String BEFORE_UPDATE_PREFIX = "evefarm-before-update-";
    private static final Pattern BEFORE_UPDATE_BACKUP = Pattern.compile(
            Pattern.quote(BEFORE_UPDATE_PREFIX) + "(\\d+(?:\\.\\d+)*)\\.db");
    private static final int KEEP_BEFORE_UPDATE_BACKUPS = 3;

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
    private final String trustedDownloadPrefix;
    private final Path workDir;
    private final Path backupDir;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public UpdateInstaller(BackupRestoreService backupRestoreService) {
        this(backupRestoreService, AppLayout.current().orElse(AppLayout.WINDOWS), ReleaseSignature.RELEASE_PUBLIC_KEY,
                TRUSTED_DOWNLOAD_PREFIX, AppPaths.appDataDir().resolve("updates"), AppPaths.backupDir());
    }

    UpdateInstaller(BackupRestoreService backupRestoreService, AppLayout layout, String publicKey,
                    String trustedDownloadPrefix, Path workDir, Path backupDir) {
        this.backupRestoreService = backupRestoreService;
        this.layout = layout;
        this.publicKey = publicKey;
        this.trustedDownloadPrefix = trustedDownloadPrefix;
        this.workDir = workDir;
        this.backupDir = backupDir;
    }

    public static Optional<Path> installDirectory() {
        String launcher = System.getProperty("jpackage.app-path");
        if (launcher == null || launcher.isBlank()) {
            return Optional.empty();
        }
        return AppLayout.current().flatMap(layout -> layout.installDirectory(Path.of(launcher)));
    }

    public boolean canInstall(Path installDir) {
        return installDir.getParent() != null && (layout == AppLayout.WINDOWS || parentIsWritable(installDir));
    }

    public boolean needsAdministrator(Path installDir) {
        return layout == AppLayout.WINDOWS && !parentIsWritable(installDir);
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

        progress.report("Downloading " + release.assetName(), 0, release.assetSize());
        download(release.assetUrl(), archive, release.assetSize(), progress);
        String signature = downloadText(release.signatureUrl());

        progress.report("Checking the signature", 0, 0);
        String sha256 = ReleaseSignature.sha256Hex(archive);
        if (!ReleaseSignature.verify(publicKey, release.version(), release.assetName(), sha256, signature)) {
            Files.deleteIfExists(archive);
            throw new SecurityException("The downloaded update isn't signed by the EVE Farm release key - "
                    + "it was not installed.");
        }

        Path staged = installDir.resolveSibling(installDir.getFileName() + ".update");
        if (!asAdministrator) {
            progress.report("Unpacking", 0, 0);
            deleteRecursively(staged);
            try {
                AppArchive.extract(archive, staged);
            } catch (IOException | RuntimeException e) {
                deleteRecursively(staged);
                throw e;
            }
            if (!layout.isAppFolder(staged)) {
                deleteRecursively(staged);
                throw new IOException("The update doesn't contain " + layout.launcher() + " - it was not installed.");
            }
        }

        progress.report("Backing up your data", 0, 0);
        backupRestoreService.backupTo(backupDir.resolve(BEFORE_UPDATE_PREFIX + release.version() + ".db"));
        pruneBeforeUpdateBackups(backupDir, KEEP_BEFORE_UPDATE_BACKUPS);

        if (asAdministrator) {
            return new PreparedUpdate(installDir, staged, archive, sha256);
        }
        Files.deleteIfExists(archive);
        return new PreparedUpdate(installDir, staged);
    }

    public boolean launchSwap(PreparedUpdate update) throws IOException {
        Files.createDirectories(workDir);
        Path log = AppPaths.appDataDir().resolve("logs").resolve("updater.log");
        Files.createDirectories(log.getParent());
        long processId = ProcessHandle.current().pid();
        if (layout == AppLayout.LINUX) {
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
        byte[] swap = administratorScript(scriptBytes("apply-update.ps1"), update, log, processId)
                .getBytes(StandardCharsets.UTF_8);
        Files.write(script, swap);
        Path elevate = workDir.resolve("elevate-update.ps1");
        Files.write(elevate, scriptBytes("elevate-update.ps1"));
        Path result = workDir.resolve("elevation.txt");
        Files.deleteIfExists(result);
        String command = elevatedCommand(script, ReleaseSignature.sha256Hex(swap),
                log.resolveSibling("update-failed.txt"));
        Process asking = elevateProcess(elevate, workDir, update, encodeCommand(command), log, result, processId)
                .start();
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

    static String administratorScript(byte[] swapScript, PreparedUpdate update, Path log, long processId) {
        return "& {\r\n" + new String(swapScript, StandardCharsets.UTF_8) + "\r\n}"
                + " -ProcessId " + processId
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
                "    throw 'the update script was changed after EVE Farm wrote it'",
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

    static ProcessBuilder elevateProcess(Path script, Path workingDirectory, PreparedUpdate update,
                                         String encodedCommand, Path log, Path result, long processId) {
        return windowsPowerShellModules(new ProcessBuilder(AppPaths.powerShell(), "-NoProfile", "-ExecutionPolicy",
                "Bypass", "-WindowStyle", "Hidden", "-File", script.toString(),
                "-ProcessId", String.valueOf(processId),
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
        List<String> command = layout == AppLayout.LINUX
                ? List.of("/bin/sh", script.toString(), String.valueOf(processId), update.installDir().toString(),
                update.stagedDir().toString(), log.toString())
                : List.of(AppPaths.powerShell(), "-NoProfile", "-ExecutionPolicy", "Bypass",
                "-WindowStyle", "Hidden", "-File", script.toString(),
                "-ProcessId", String.valueOf(processId),
                "-InstallDir", update.installDir().toString(),
                "-StagedDir", update.stagedDir().toString(),
                "-LogFile", log.toString());
        ProcessBuilder swap = new ProcessBuilder(command)
                .directory(workingDirectory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD);
        if (layout == AppLayout.LINUX) {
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
    }

    private void download(String url, Path target, long expectedSize, Progress progress) throws IOException {
        try (InputStream in = open(url); OutputStream out = Files.newOutputStream(target)) {
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_DOWNLOAD_BYTES || (expectedSize > 0 && total > expectedSize)) {
                    throw new IOException("The download is larger than the release says - stopped.");
                }
                out.write(buffer, 0, read);
                progress.report("Downloading", total, expectedSize);
            }
        }
    }

    private String downloadText(String url) throws IOException {
        try (InputStream in = open(url)) {
            byte[] bytes = in.readNBytes(4096);
            return new String(bytes, StandardCharsets.US_ASCII).trim();
        }
    }

    private InputStream open(String url) throws IOException {
        if (!url.startsWith(trustedDownloadPrefix)) {
            throw new IOException("Refusing to download an update from " + url);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(10))
                .header("User-Agent", AppInfo.userAgent())
                .GET()
                .build();
        try {
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() / 100 != 2) {
                response.body().close();
                throw new IOException("Download failed: HTTP " + response.statusCode());
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading the update", e);
        }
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
        } catch (IOException ignored) {
        }
    }
}
