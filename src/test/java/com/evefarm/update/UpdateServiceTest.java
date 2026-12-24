package com.evefarm.update;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.util.Platform;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateServiceTest {

    private static final String RELEASE = """
            {
              "tag_name": "v1.4.0",
              "name": "Isolated Tech 1.4.0",
              "body": "- Officer drops\\n- Backups",
              "html_url": "https://github.com/alexandruconea/evefarm/releases/tag/v1.4.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {"name": "EVEFarm-1.4.0-win64.zip", "browser_download_url": "https://example/former", "size": 1},
                {"name": "EVEFarm-1.4.0-win64.zip.sig", "browser_download_url": "https://example/former-sig"},
                {"name": "EVEFarm-1.4.0-linux-x64.tar.gz", "browser_download_url": "https://example/former-tgz"},
                {"name": "IsolatedTech-1.4.0-win64.zip.sha256", "browser_download_url": "https://example/sha"},
                {"name": "IsolatedTech-1.4.0-win64.zip", "browser_download_url": "https://example/zip",
                 "size": 76600000},
                {"name": "IsolatedTech-1.4.0-win64.zip.sig", "browser_download_url": "https://example/sig"},
                {"name": "IsolatedTech-1.4.0-linux-x64.tar.gz", "browser_download_url": "https://example/tgz",
                 "size": 71200000},
                {"name": "IsolatedTech-1.4.0-linux-x64.tar.gz.sig", "browser_download_url": "https://example/tgz-sig"}
              ]
            }
            """;

    private HttpServer server;
    private SettingsDao settings;
    private volatile int status = 200;
    private volatile String body = RELEASE;

    @BeforeEach
    void setUp() throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        settings = new SettingsDao(database);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/latest", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/former-name/latest", exchange -> {
            exchange.getResponseHeaders().add("Location", "/latest");
            exchange.sendResponseHeaders(301, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private UpdateService service() {
        return service("/latest");
    }

    private UpdateService service(String path) {
        return new UpdateService(settings, "http://127.0.0.1:" + server.getAddress().getPort() + path,
                AppLayout.WINDOWS);
    }

    @Test
    void aNewerReleaseIsFoundWithItsSignedZip() throws Exception {
        ReleaseInfo release = service().findNewerRelease("1.3.0").orElseThrow();

        assertEquals("1.4.0", release.version());
        assertEquals("IsolatedTech-1.4.0-win64.zip", release.assetName());
        assertEquals("https://example/zip", release.assetUrl());
        assertEquals("https://example/sig", release.signatureUrl());
        assertEquals(76_600_000, release.assetSize());
        assertTrue(release.notes().contains("Officer drops"));
    }

    @Test
    void updatesGoOnAfterTheRepositoryIsRenamed() throws Exception {
        String download = "https://github.com/alexandruconea/isolated-tech/releases/download/v1.4.0/"
                + "IsolatedTech-1.4.0-win64.zip";
        body = RELEASE.replace("https://example/zip", download).replace("https://example/sig", download + ".sig");

        ReleaseInfo release = service("/former-name/latest").findNewerRelease("1.3.0").orElseThrow();

        assertEquals(download, release.assetUrl());
        assertTrue(UpdateInstaller.isOwnDownload(release.assetUrl()));
        assertTrue(UpdateInstaller.isOwnDownload(release.signatureUrl()));
    }

    @Test
    void linuxGetsTheSignedTarGzOfTheSameRelease() throws Exception {
        ReleaseInfo release = UpdateService.parseRelease(new ObjectMapper().readTree(RELEASE), AppLayout.LINUX)
                .orElseThrow();

        assertEquals("IsolatedTech-1.4.0-linux-x64.tar.gz", release.assetName());
        assertEquals("https://example/tgz", release.assetUrl());
        assertEquals("https://example/tgz-sig", release.signatureUrl());
        assertEquals(71_200_000, release.assetSize());
    }

    @Test
    void aCopyInstalledUnderTheFormerNameGetsThePackageWithThatName() throws Exception {
        ReleaseInfo release = UpdateService.parseRelease(new ObjectMapper().readTree(RELEASE),
                new AppLayout(Platform.WINDOWS, AppLayout.FORMER_NAME)).orElseThrow();

        assertEquals("EVEFarm-1.4.0-win64.zip", release.assetName());
        assertEquals("https://example/former", release.assetUrl());
        assertEquals("https://example/former-sig", release.signatureUrl());
    }

    @Test
    void aSystemWithoutABuildIsOnlyShownTheReleasePage() throws Exception {
        ReleaseInfo release = UpdateService.parseRelease(new ObjectMapper().readTree(RELEASE), null).orElseThrow();

        assertEquals("1.4.0", release.version());
        assertNull(release.assetUrl());
        assertNull(release.signatureUrl());
    }

    @Test
    void theSameOrAnOlderVersionIsNotOffered() throws Exception {
        assertEquals(Optional.empty(), service().findNewerRelease("1.4.0"));
        assertEquals(Optional.empty(), service().findNewerRelease("1.10.0"));
    }

    @Test
    void noReleasesYetIsNotAnError() throws Exception {
        status = 404;
        body = "{\"message\":\"Not Found\"}";
        assertEquals(Optional.empty(), service().findNewerRelease("1.3.0"));
    }

    @Test
    void draftsAndPrereleasesAreIgnoredAndMissingAssetsAreReported() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        assertFalse(UpdateService.parseRelease(mapper.readTree(RELEASE.replace("\"draft\": false", "\"draft\": true")),
                AppLayout.WINDOWS).isPresent());
        assertFalse(UpdateService.parseRelease(
                mapper.readTree(RELEASE.replace("\"prerelease\": false", "\"prerelease\": true")), AppLayout.WINDOWS)
                .isPresent());

        ReleaseInfo manual = UpdateService.parseRelease(mapper.readTree(
                "{\"tag_name\":\"1.3\",\"html_url\":\"https://x\",\"assets\":[{\"name\":"
                        + "\"IsolatedTech-1.3.0-win64.zip\"}]}"),
                AppLayout.WINDOWS).orElseThrow();
        assertEquals("1.3", manual.version());
        assertNull(manual.assetUrl(), "a hand-made release without the expected zip name can't be installed automatically");
    }

    @Test
    void aTagThatIsNotAPlainVersionIsNeverOffered() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        for (String tag : new String[]{"v9.9.9<img src='https://example/x.png'>", "v../../9.9.9", "v9.9.9 ", "",
                "v9.9.9.9.9", "latest"}) {
            assertFalse(UpdateService.parseRelease(mapper.readTree(
                    RELEASE.replace("\"tag_name\": \"v1.4.0\"", "\"tag_name\": " + mapper.writeValueAsString(tag))),
                    AppLayout.WINDOWS).isPresent(), tag);
        }
    }

    @Test
    void aSkippedVersionIsRemembered() throws Exception {
        UpdateService service = service();
        ReleaseInfo release = service.findNewerRelease("1.3.0").orElseThrow();
        assertFalse(service.isSkipped(release));
        service.skip(release);
        assertTrue(service.isSkipped(release));
        assertTrue(service.isAutoCheckEnabled(), "checking is on by default");
    }
}
