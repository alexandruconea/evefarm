package com.evefarm.update;

import com.evefarm.util.Platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

record AppLayout(Platform platform, String name) {

    static final String NAME = "IsolatedTech";
    static final String FORMER_NAME = "EVEFarm";
    static final AppLayout WINDOWS = new AppLayout(Platform.WINDOWS, NAME);
    static final AppLayout LINUX = new AppLayout(Platform.LINUX, NAME);

    private static final Set<String> X64 = Set.of("amd64", "x86_64");

    static Optional<AppLayout> current() {
        return of(Platform.current(), System.getProperty("os.arch", ""), System.getProperty("jpackage.app-path", ""));
    }

    static Optional<AppLayout> of(Platform platform, String arch, String startedFrom) {
        String launcher = startedFrom.substring(startedFrom.replace('\\', '/').lastIndexOf('/') + 1);
        String name = launcher.equalsIgnoreCase(FORMER_NAME) || launcher.equalsIgnoreCase(FORMER_NAME + ".exe")
                ? FORMER_NAME : NAME;
        return switch (platform) {
            case WINDOWS -> Optional.of(new AppLayout(platform, name));
            case LINUX -> X64.contains(arch.toLowerCase(Locale.ROOT))
                    ? Optional.of(new AppLayout(platform, name)) : Optional.empty();
            default -> Optional.empty();
        };
    }

    boolean isLinux() {
        return platform == Platform.LINUX;
    }

    String launcher() {
        return isLinux() ? "bin/" + name : name + ".exe";
    }

    String assetName(String version) {
        return name + "-" + version + (isLinux() ? "-linux-x64.tar.gz" : "-win64.zip");
    }

    boolean isAppFolder(Path dir) {
        return dir != null && Files.isRegularFile(dir.resolve(launcher()))
                && Files.isRegularFile(dir.resolve(isLinux() ? "lib/app/evefarm.jar" : "app/evefarm.jar"));
    }

    Optional<Path> installDirectory(Path launcherPath) {
        Path dir = launcherPath.toAbsolutePath().getParent();
        if (isLinux() && dir != null) {
            dir = dir.getParent();
        }
        return isAppFolder(dir) ? Optional.of(dir) : Optional.empty();
    }
}
