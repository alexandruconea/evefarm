package com.evefarm.update;

import com.evefarm.util.AppInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

final class LinuxMenuEntry {

    private static final Logger LOG = Logger.getLogger(LinuxMenuEntry.class.getName());
    private static final String FORMER_NAME = "Name=" + AppInfo.FORMER_NAME;
    private static final String STARTS = "Exec=\"";

    private LinuxMenuEntry() {
    }

    static Path file() {
        String data = System.getenv("XDG_DATA_HOME");
        return (data == null || data.isBlank() ? Path.of(System.getProperty("user.home"), ".local", "share")
                : Path.of(data)).resolve("applications").resolve("evefarm.desktop");
    }

    static void takeTheNewName(Path entry, Path launcher) {
        try {
            if (!Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            List<String> lines = Files.readAllLines(entry);
            if (lines.contains(FORMER_NAME) && starts(lines, launcher)) {
                Path renamed = entry.resolveSibling(entry.getFileName() + ".new");
                Files.write(renamed, lines.stream()
                        .map(line -> line.equals(FORMER_NAME) ? "Name=" + AppInfo.NAME : line).toList());
                Files.move(renamed, entry, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOG.log(Level.INFO, "The applications menu keeps the former name of the app", e);
        }
    }

    private static boolean starts(List<String> lines, Path launcher) throws IOException {
        for (String line : lines) {
            if (line.startsWith(STARTS) && line.endsWith("\"")) {
                return Files.isSameFile(Path.of(line.substring(STARTS.length(), line.length() - 1)), launcher);
            }
        }
        return false;
    }
}
