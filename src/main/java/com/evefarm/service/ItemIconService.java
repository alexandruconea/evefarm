package com.evefarm.service;

import com.evefarm.esi.EsiConfig;
import com.evefarm.util.Http;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.swing.CellRendererPane;
import javax.swing.Icon;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

public final class ItemIconService {

    private static final Logger LOG = Logger.getLogger(ItemIconService.class.getName());
    public static final int RENDER_SIZE = 20;
    private static final int CONCURRENCY = 6;
    private static final int KEPT_IN_MEMORY = 3_000;
    private static final Duration SILENCE_LIMIT = Duration.ofSeconds(15);
    private static final Duration OFFLINE_PAUSE = Duration.ofSeconds(30);
    private static final Duration FAILED_IMAGE_PAUSE = Duration.ofMinutes(10);

    public record EveImage(String category, long id, String variation) {

        public static EveImage portrait(long characterId) {
            return new EveImage("characters", characterId, "portrait");
        }

        public static EveImage logo(long corporationOrFactionId) {
            return new EveImage("corporations", corporationOrFactionId, "logo");
        }

        public static EveImage allianceLogo(long allianceId) {
            return new EveImage("alliances", allianceId, "logo");
        }

        public static EveImage item(long typeId) {
            return new EveImage("types", typeId, "icon");
        }

        public static EveImage blueprint(long typeId, boolean copy) {
            return new EveImage("types", typeId, copy ? "bpc" : "bp");
        }

        List<String> urls() {
            return variations().map(name -> "https://images.evetech.net/" + category + "/" + id + "/" + name
                    + "?size=64").toList();
        }

        private Stream<String> variations() {
            return switch (variation) {
                case "icon" -> Stream.of("icon", "bpc", "relic");
                case "bp", "bpc" -> Stream.of(variation, "icon");
                default -> Stream.of(variation);
            };
        }

        String cacheFileName() {
            return category + "-" + id + "-" + variation + ".img";
        }
    }

    private record Picture(EveImage image, int pixels) {
    }

    private final Executor executor = newestFirst();
    private final Map<Picture, BufferedImage> pictures = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Picture, BufferedImage> eldest) {
            return size() > KEPT_IN_MEMORY;
        }
    };
    private final Map<Picture, Set<Component>> waiting = new HashMap<>();
    private final Map<EveImage, Instant> retryAt = new HashMap<>();
    private final Path cacheFolder;
    private volatile Instant offlineUntil = Instant.EPOCH;

    public ItemIconService(Path cacheFolder) {
        this.cacheFolder = cacheFolder;
    }

    private static Executor newestFirst() {
        LinkedBlockingDeque<Runnable> tasks = new LinkedBlockingDeque<>() {
            @Override
            public boolean offer(Runnable task) {
                return offerFirst(task);
            }
        };
        return new ThreadPoolExecutor(CONCURRENCY, CONCURRENCY, 0, TimeUnit.SECONDS, tasks, task -> {
            Thread thread = new Thread(task, "item-icon-fetch");
            thread.setDaemon(true);
            return thread;
        });
    }

    public Icon liveImage(EveImage image, int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                if (image == null) {
                    return;
                }
                double scale = graphics instanceof Graphics2D g2 ? g2.getTransform().getScaleX() : 1;
                Picture picture = new Picture(image, Math.max(size, (int) Math.round(size * scale)));
                BufferedImage ready = pictures.get(picture);
                if (ready == null) {
                    request(picture, shownIn(component));
                } else {
                    graphics.drawImage(ready, x, y, size, size, null);
                }
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static Component shownIn(Component painted) {
        Container cells = painted == null ? null : SwingUtilities.getAncestorOfClass(CellRendererPane.class, painted);
        return cells == null ? painted : cells.getParent();
    }

    private void request(Picture picture, Component shownIn) {
        Instant retry = retryAt.get(picture.image());
        if (retry != null && Instant.now().isBefore(retry)) {
            return;
        }
        Set<Component> components = waiting.get(picture);
        if (components == null) {
            components = new HashSet<>();
            waiting.put(picture, components);
            executor.execute(() -> load(picture));
        }
        if (shownIn != null) {
            components.add(shownIn);
        }
    }

    private void load(Picture picture) {
        BufferedImage ready = null;
        try {
            BufferedImage raw = read(picture.image());
            ready = raw == null ? null : scaled(raw, picture.pixels());
        } finally {
            BufferedImage loaded = ready;
            SwingUtilities.invokeLater(() -> loaded(picture, loaded));
        }
    }

    private void loaded(Picture picture, BufferedImage ready) {
        Set<Component> components = waiting.remove(picture);
        if (ready == null) {
            Instant now = Instant.now();
            retryAt.put(picture.image(), now.isBefore(offlineUntil) ? offlineUntil : now.plus(FAILED_IMAGE_PAUSE));
            return;
        }
        retryAt.remove(picture.image());
        pictures.put(picture, ready);
        components.forEach(Component::repaint);
    }

    private BufferedImage read(EveImage image) {
        Path cacheFile = cacheFolder.resolve(image.cacheFileName());
        try {
            BufferedImage cached = Files.exists(cacheFile) ? decoded(Files.readAllBytes(cacheFile)) : null;
            if (cached != null) {
                return cached;
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to read the cached image " + cacheFile.getFileName(), e);
        }
        for (String url : image.urls()) {
            byte[] bytes = download(url);
            BufferedImage downloaded = bytes == null ? null : decoded(bytes);
            if (downloaded != null) {
                try {
                    writeCache(cacheFile, bytes);
                } catch (IOException e) {
                    LOG.log(Level.WARNING, "Failed to cache the image " + cacheFile.getFileName(), e);
                }
                return downloaded;
            }
        }
        return null;
    }

    private static BufferedImage decoded(byte[] bytes) {
        try {
            return ImageIO.read(new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes)));
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "An image couldn't be read", e);
            return null;
        }
    }

    static void writeCache(Path cacheFile, byte[] bytes) throws IOException {
        Files.createDirectories(cacheFile.getParent());
        Path partial = cacheFile.resolveSibling("." + cacheFile.getFileName() + "." + UUID.randomUUID() + ".partial");
        try {
            Files.write(partial, bytes);
            BackupRestoreService.moveReplacing(partial, cacheFile);
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    byte[] download(String url) {
        if (Instant.now().isBefore(offlineUntil)) {
            return null;
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", EsiConfig.USER_AGENT)
                .GET()
                .build();
        try {
            HttpResponse<byte[]> response =
                    Http.DIRECT.send(request, HttpResponse.BodyHandlers.ofByteArray(), SILENCE_LIMIT);
            return response.statusCode() / 100 == 2 ? response.body() : null;
        } catch (ConnectException e) {
            offlineUntil = Instant.now().plus(OFFLINE_PAUSE);
            LOG.warning("Couldn't connect to " + request.uri().getHost() + " (" + e + "); not fetching icons for "
                    + OFFLINE_PAUSE.toSeconds() + " seconds");
            return null;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            LOG.log(Level.WARNING, "Failed to fetch " + url, e);
            return null;
        }
    }

    static BufferedImage scaled(BufferedImage raw, int size) {
        BufferedImage current = raw;
        for (int step = raw.getWidth() / 2; step > size; step /= 2) {
            current = drawn(current, step);
        }
        return drawn(current, size);
    }

    private static BufferedImage drawn(BufferedImage image, int size) {
        BufferedImage buffered = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = buffered.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(image, 0, 0, size, size, null);
        g2.dispose();
        return buffered;
    }
}
