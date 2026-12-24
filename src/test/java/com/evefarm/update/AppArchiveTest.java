package com.evefarm.update;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppArchiveTest {

    @TempDir
    Path temp;

    private Path archive(TarFixture.Entry... entries) throws IOException {
        Path archive = temp.resolve("IsolatedTech-1.4.0-linux-x64.tar.gz");
        Files.write(archive, TarFixture.tarGz(entries));
        return archive;
    }

    private static void unpack(Path archive, Path target) throws IOException {
        AppArchive.extract(archive, AppLayout.NAME, target);
    }

    private Path out() {
        return temp.resolve("IsolatedTech.update");
    }

    @Test
    void theAppFolderIsUnpackedWithoutItsTopFolder() throws Exception {
        Path archive = archive(
                TarFixture.directory("IsolatedTech/"),
                TarFixture.directory("IsolatedTech/bin/"),
                TarFixture.file("IsolatedTech/bin/IsolatedTech", "launcher", 0755),
                TarFixture.file("IsolatedTech/lib/app/evefarm.jar", "jar", 0644),
                TarFixture.file("IsolatedTech/lib/runtime/conf/empty.txt", "", 0644));

        unpack(archive, out());

        assertEquals("launcher", Files.readString(out().resolve("bin").resolve("IsolatedTech")));
        assertEquals("jar", Files.readString(out().resolve("lib").resolve("app").resolve("evefarm.jar")));
        assertEquals("", Files.readString(out().resolve("lib/runtime/conf/empty.txt")));
        assertTrue(AppLayout.LINUX.isAppFolder(out()));
    }

    @Test
    void filesBiggerThanOneBlockKeepAllTheirBytes() throws Exception {
        String content = "0123456789abcdef".repeat(700);
        unpack(archive(TarFixture.file("IsolatedTech/lib/app/evefarm.jar", content, 0644),
                TarFixture.file("IsolatedTech/after.txt", "next", 0644)), out());

        assertEquals(content, Files.readString(out().resolve("lib").resolve("app").resolve("evefarm.jar")));
        assertEquals("next", Files.readString(out().resolve("after.txt")));
    }

    @Test
    void longNamesFromPaxAndGnuHeadersAreUsed() throws Exception {
        String deep = "IsolatedTech/lib/runtime/legal/" + "x".repeat(90) + "/LICENSE";
        String gnu = "IsolatedTech/lib/runtime/conf/" + "y".repeat(90) + "/settings.txt";
        unpack(archive(TarFixture.file(deep, "pax", 0644), TarFixture.gnuLongName(gnu, "gnu")), out());

        assertEquals("pax", Files.readString(out().resolve(deep.substring("IsolatedTech/".length()))));
        assertEquals("gnu", Files.readString(out().resolve(gnu.substring("IsolatedTech/".length()))));
    }

    @Test
    void paxRecordsAreReadByTheirLength() throws Exception {
        byte[] records = concat(TarFixture.paxRecord("path", "IsolatedTech/a b=c.txt"),
                TarFixture.paxRecord("size", "12"));

        assertEquals(Map.of("path", "IsolatedTech/a b=c.txt", "size", "12"), AppArchive.paxRecords(records));
        assertThrows(IOException.class, () -> AppArchive.paxRecords("99 path=x\n".getBytes()));
    }

    @Test
    void entriesOutsideTheAppFolderOrEscapingItAreRejected() throws Exception {
        assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.file("other/evil.txt", "boom", 0644)), out()));
        assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.file("IsolatedTech/../../evil.txt", "boom", 0644)), temp.resolve("second")));
        assertFalse(Files.exists(temp.resolve("evil.txt")));
        assertFalse(Files.exists(temp.getParent().resolve("evil.txt")));
    }

    @Test
    void linksToAbsolutePathsOrOutsideTheFolderAreRejected() throws Exception {
        assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.link("IsolatedTech/lib/passwd", "/etc/passwd")), out()));
        assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.link("IsolatedTech/lib/up", "../../outside")), temp.resolve("second")));
    }

    @Test
    void hardLinksAndDevicesAreRejected() throws Exception {
        IOException error = assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.file("IsolatedTech/a.txt", "a", 0644),
                TarFixture.hardLink("IsolatedTech/b.txt", "IsolatedTech/a.txt")), out()));

        assertTrue(error.getMessage().contains("Unsupported"));
    }

    @Test
    void aDamagedHeaderIsRejected() throws Exception {
        byte[] tar = TarFixture.tar(TarFixture.file("IsolatedTech/a.txt", "a", 0644));
        tar[10] ^= 0x01;
        Path archive = temp.resolve("damaged.tar.gz");
        Files.write(archive, TarFixture.gzip(tar));

        IOException error = assertThrows(IOException.class, () -> unpack(archive, out()));
        assertTrue(error.getMessage().contains("checksum"));
    }

    @Test
    void aTruncatedArchiveIsRejected() throws Exception {
        byte[] tar = TarFixture.tar(TarFixture.file("IsolatedTech/a.txt", "x".repeat(2000), 0644));
        Path archive = temp.resolve("short.tar.gz");
        Files.write(archive, TarFixture.gzip(Arrays.copyOf(tar, 1024)));

        assertThrows(IOException.class, () -> unpack(archive, out()));
    }

    @Test
    void theLimitsStopOversizedOrCrowdedArchives() throws Exception {
        Path big = archive(TarFixture.file("IsolatedTech/app.jar", "content larger than the limit", 0644));
        IOException tooLarge = assertThrows(IOException.class,
                () -> AppArchive.extractTarGz(big, AppLayout.NAME, out(), 8, 10));
        assertTrue(tooLarge.getMessage().contains("too large"));

        Path many = archive(TarFixture.file("IsolatedTech/one.txt", "1", 0644),
                TarFixture.file("IsolatedTech/two.txt", "2", 0644));
        IOException tooMany = assertThrows(IOException.class,
                () -> AppArchive.extractTarGz(many, AppLayout.NAME, temp.resolve("many"), 1024, 1));
        assertTrue(tooMany.getMessage().contains("too many files"));
    }

    @Test
    void theModeKeepsTheExecutableBitButNeverGivesOthersWriteAccess() {
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                        PosixFilePermission.OWNER_EXECUTE, PosixFilePermission.GROUP_READ,
                        PosixFilePermission.GROUP_EXECUTE, PosixFilePermission.OTHERS_READ,
                        PosixFilePermission.OTHERS_EXECUTE),
                AppArchive.permissions(0777));
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.GROUP_READ, PosixFilePermission.OTHERS_READ), AppArchive.permissions(0644));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void onLinuxTheLauncherStaysExecutableAndLinksInsideTheFolderWork() throws Exception {
        unpack(archive(
                TarFixture.file("IsolatedTech/bin/IsolatedTech", "launcher", 0755),
                TarFixture.file("IsolatedTech/lib/runtime/legal/java.base/LICENSE", "license", 0644),
                TarFixture.link("IsolatedTech/lib/runtime/legal/java.sql/LICENSE", "../java.base/LICENSE")), out());

        assertTrue(Files.isExecutable(out().resolve("bin").resolve("IsolatedTech")));
        Path link = out().resolve("lib/runtime/legal/java.sql/LICENSE");
        assertTrue(Files.isSymbolicLink(link));
        assertEquals("license", Files.readString(link));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aLinkThatOnlyLooksInsideTheFolderIsRejected() throws Exception {
        IOException error = assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.directory("IsolatedTech/lib/"),
                TarFixture.link("IsolatedTech/lib/up", ".."),
                TarFixture.link("IsolatedTech/lib/up/escape", "../outside.txt")), out()));

        assertTrue(error.getMessage().contains("link"));
        assertFalse(Files.exists(temp.resolve("outside.txt")));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aLinkThatLeavesTheFolderThroughAnotherLinkIsRejected() throws Exception {
        Files.writeString(temp.resolve("secret.txt"), "not part of the app");

        IOException error = assertThrows(IOException.class, () -> unpack(archive(
                TarFixture.link("IsolatedTech/here", "."),
                TarFixture.link("IsolatedTech/secret", "here/../secret.txt")), out()));

        assertTrue(error.getMessage().contains("Unsafe link"));
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] both = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, both, first.length, second.length);
        return both;
    }
}
