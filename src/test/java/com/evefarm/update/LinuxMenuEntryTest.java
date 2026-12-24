package com.evefarm.update;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledOnOs(OS.LINUX)
class LinuxMenuEntryTest {

    @TempDir
    Path temp;
    private Path launcher;
    private Path entry;

    @BeforeEach
    void installTheApp() throws Exception {
        launcher = Files.createDirectories(temp.resolve("My Apps/EVEFarm/bin")).resolve("EVEFarm");
        Files.writeString(launcher, "launcher");
        entry = Files.createDirectories(temp.resolve("applications")).resolve("evefarm.desktop");
    }

    private String entry(String name, Path starts) {
        return String.join("\n", "[Desktop Entry]", "Type=Application", "Name=" + name, "Exec=\"" + starts + "\"",
                "Icon=" + starts, "StartupWMClass=com-evefarm-Main", "");
    }

    @Test
    void theEntryMadeUnderTheFormerNameShowsTheNewOne() throws Exception {
        String yours = "[Desktop Action Wiki]\nName=EVE University\nExec=xdg-open https://wiki.eveuniversity.org\n";
        Files.writeString(entry, entry("EVE Farm", launcher) + yours);

        LinuxMenuEntry.takeTheNewName(entry, launcher);

        assertEquals(entry("Isolated Tech", launcher) + yours, Files.readString(entry));
        try (Stream<Path> files = Files.list(entry.getParent())) {
            assertEquals(List.of(entry), files.toList());
        }
    }

    @Test
    void aLinkToTheFolderOfTheAppIsTheSameApp() throws Exception {
        Path link = Files.createSymbolicLink(temp.resolve("home"), temp.resolve("My Apps"));
        Files.writeString(entry, entry("EVE Farm", link.resolve("EVEFarm/bin/EVEFarm")));

        LinuxMenuEntry.takeTheNewName(entry, launcher);

        assertTrue(Files.readString(entry).contains("\nName=Isolated Tech\n"));
    }

    @Test
    void anEntryYouNamedYourselfOrOfAnotherCopyIsLeftAlone() throws Exception {
        Path other = Files.writeString(launcher.resolveSibling("other"), "another copy");
        for (String text : new String[]{entry("My ISK", launcher), entry("EVE Farm", other),
                entry("EVE Farm", temp.resolve("gone")), "Name=EVE Farm\n"}) {
            Files.writeString(entry, text);
            LinuxMenuEntry.takeTheNewName(entry, launcher);
            assertEquals(text, Files.readString(entry));
        }
    }

    @Test
    void withoutAnEntryNothingIsMade() throws IOException {
        LinuxMenuEntry.takeTheNewName(entry, launcher);

        assertTrue(Files.notExists(entry));
    }
}
