package com.evefarm.esi;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EsiHttpClientTest {

    private record Reply(int status, Map<String, String> headers, String body) {
    }

    private record Seen(String method, String path, String query, String compatibilityDate, String authorization) {
    }

    private final Deque<Reply> replies = new ArrayDeque<>();
    private final List<Seen> seen = Collections.synchronizedList(new ArrayList<>());
    private final List<Integer> waits = new ArrayList<>();
    private HttpServer server;
    private EsiHttpClient client;
    private final CountDownLatch testOver = new CountDownLatch(1);

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seen.add(new Seen(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                    exchange.getRequestURI().getQuery(), exchange.getRequestHeaders().getFirst("X-Compatibility-Date"),
                    exchange.getRequestHeaders().getFirst("Authorization")));
            Reply reply = replies.removeFirst();
            reply.headers().forEach((name, value) -> exchange.getResponseHeaders().add(name, value));
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(reply.status(), bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        client = client(Duration.ofSeconds(20));
    }

    private EsiHttpClient client(Duration silenceLimit) {
        return new EsiHttpClient("http://127.0.0.1:" + server.getAddress().getPort(), waits::add, silenceLimit);
    }

    @AfterEach
    void stopServer() {
        testOver.countDown();
        server.stop(0);
    }

    @Test
    @Timeout(20)
    void anAnswerThatStopsHalfwayFailsInsteadOfWaitingForever() {
        server.createContext("/markets/prices/", exchange -> {
            exchange.sendResponseHeaders(200, 1_000);
            exchange.getResponseBody().write("[{\"type_id\":34,".getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
            try {
                testOver.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> client(Duration.ofMillis(800)).get("/markets/prices/", null, Map.of()));

        assertInstanceOf(HttpTimeoutException.class, error.getCause());
    }

    @Test
    void requestsCarryTheCompatibilityDateInsteadOfAVersionInThePath() {
        replies.add(new Reply(200, Map.of(), "{\"players\":1}"));

        String body = client.get("/status/", "token", Map.of("type_id", "34"));

        assertEquals("{\"players\":1}", body);
        assertEquals(new Seen("GET", "/status/", "type_id=34", EsiConfig.COMPATIBILITY_DATE, "Bearer token"),
                seen.getFirst());
    }

    @Test
    void aDestinationIsSentInTheAddress() {
        replies.add(new Reply(204, Map.of(), ""));

        new AutopilotApi(client).addWaypoint(30_000_142L, true, "token");

        Seen request = seen.getFirst();
        assertEquals("POST /ui/autopilot/waypoint/", request.method() + " " + request.path());
        assertEquals(Set.of("destination_id=30000142", "clear_other_waypoints=true", "add_to_beginning=false"),
                Set.of(request.query().split("&")));
        assertEquals("Bearer token", request.authorization());
    }

    @Test
    void everyPageIsFetched() {
        replies.add(new Reply(200, Map.of("X-Pages", "3"), "[1]"));
        replies.add(new Reply(200, Map.of("X-Pages", "3"), "[2]"));
        replies.add(new Reply(200, Map.of("X-Pages", "3"), "[3]"));

        assertEquals(List.of("[1]", "[2]", "[3]"), client.getAllPages("/markets/10000002/orders/", null, Map.of()));
        assertEquals(List.of("page=1", "page=2", "page=3"), seen.stream().map(Seen::query).toList());
    }

    @Test
    void pagesFromTwoDifferentSnapshotsAreReadAgain() {
        replies.add(new Reply(200, Map.of("X-Pages", "2", "Last-Modified", "Fri, 09 Oct 2026 10:00:00 GMT"), "[1a]"));
        replies.add(new Reply(200, Map.of("X-Pages", "2", "Last-Modified", "Fri, 09 Oct 2026 11:00:00 GMT"), "[2b]"));
        replies.add(new Reply(200, Map.of("X-Pages", "2", "Last-Modified", "Fri, 09 Oct 2026 11:00:00 GMT"), "[1b]"));
        replies.add(new Reply(200, Map.of("X-Pages", "2", "Last-Modified", "Fri, 09 Oct 2026 11:00:00 GMT"), "[2b]"));

        assertEquals(List.of("[1b]", "[2b]"), client.getAllPages("/characters/1/assets/", "token", Map.of()));
        assertEquals(4, seen.size());
    }

    @Test
    void aRateLimitedRequestIsRetriedAfterTheWaitEsiAsksFor() {
        replies.add(new Reply(429, Map.of("Retry-After", "7"), ""));
        replies.add(new Reply(200, Map.of(), "[]"));

        assertEquals("[]", client.get("/markets/prices/", null, Map.of()));
        assertEquals(List.of(7), waits);
        assertEquals(2, seen.size());
    }

    @Test
    void whenTheErrorBudgetRunsLowTheNextRequestWaitsForTheReset() {
        replies.add(new Reply(200, Map.of("X-Esi-Error-Limit-Remain", "3", "X-Esi-Error-Limit-Reset", "9"), "[]"));
        replies.add(new Reply(200, Map.of("X-Esi-Error-Limit-Remain", "100", "X-Esi-Error-Limit-Reset", "60"), "[]"));

        client.get("/markets/prices/", null, Map.of());
        client.get("/markets/prices/", null, Map.of());

        assertEquals(List.of(9), waits);
    }

    @Test
    void anErrorLimitWithoutAResetTimeStillWaitsBeforeRetrying() {
        replies.add(new Reply(420, Map.of("X-Esi-Error-Limit-Remain", "0", "X-Esi-Error-Limit-Reset", "0"), ""));
        replies.add(new Reply(200, Map.of(), "[]"));

        assertEquals("[]", client.get("/markets/prices/", null, Map.of()));
        assertEquals(List.of(1), waits);
    }

    @Test
    void unreadableNumberHeadersAreIgnored() {
        replies.add(new Reply(200, Map.of("X-Pages", "lots", "X-Esi-Error-Limit-Remain", "?"), "[1]"));

        assertEquals(List.of("[1]"), client.getAllPages("/markets/10000002/orders/", null, Map.of()));
        assertEquals(1, seen.size());
    }

    @Test
    void anErrorAnswerIsReportedWithItsStatus() {
        replies.add(new Reply(404, Map.of(), "{\"error\":\"Type not found\"}"));

        EsiException error = assertThrows(EsiException.class,
                () -> client.get("/universe/types/1/", null, Map.of()));

        assertEquals(404, error.statusCode());
    }

    @Test
    void retryAfterIsHonouredWithinSaneBounds() {
        assertEquals(12, EsiHttpClient.retryAfterSeconds(Optional.of("12")));
        assertEquals(5, EsiHttpClient.retryAfterSeconds(Optional.empty()), "no header -> default wait");
        assertEquals(5, EsiHttpClient.retryAfterSeconds(Optional.of("Wed, 21 Oct 2026 07:28:00 GMT")),
                "an HTTP-date isn't parsed -> default wait");
        assertEquals(60, EsiHttpClient.retryAfterSeconds(Optional.of("3600")), "never block a thread for an hour");
        assertEquals(1, EsiHttpClient.retryAfterSeconds(Optional.of("0")));
    }

    @Test
    void cacheTimesSayHowOldTheDataIsAndWhenEveHasNewData() {
        Instant served = Instant.parse("2026-10-12T15:18:22Z");

        EsiHttpClient.Cached cached = EsiHttpClient.cached("[]", served, Instant.parse("2026-10-12T14:22:08Z"),
                Instant.parse("2026-10-12T15:22:08Z"));

        assertEquals(Duration.ofSeconds(56 * 60 + 14), cached.age());
        assertEquals(Duration.ofSeconds(3 * 60 + 46), cached.freshFor());
        assertNull(EsiHttpClient.cached("[]", served, null, null).freshFor(), "unknown without the headers");
        assertEquals(Duration.ZERO, EsiHttpClient.cached("[]", served, null, null).age());
        assertEquals(Duration.ZERO, EsiHttpClient.cached("[]", served, served, served.minusSeconds(5)).freshFor());
    }

    @Test
    void cacheHeadersAreReadAsEveSendsThem() {
        Instant now = Instant.now();
        replies.add(new Reply(200, Map.of(
                "Last-Modified", DateTimeFormatter.RFC_1123_DATE_TIME.format(now.minus(Duration.ofMinutes(10))
                        .atZone(ZoneOffset.UTC)),
                "Expires", DateTimeFormatter.RFC_1123_DATE_TIME.format(now.plus(Duration.ofMinutes(50))
                        .atZone(ZoneOffset.UTC))), "[{\"corporation_id\":1000043,\"loyalty_points\":500}]"));

        EsiHttpClient.Cached cached = client.getCached("/characters/42/loyalty/points/", "token", Map.of());

        assertEquals("[{\"corporation_id\":1000043,\"loyalty_points\":500}]", cached.body());
        assertTrue(Math.abs(cached.age().minus(Duration.ofMinutes(10)).toSeconds()) <= 5, cached.age().toString());
        assertTrue(Math.abs(cached.freshFor().minus(Duration.ofMinutes(50)).toSeconds()) <= 5,
                cached.freshFor().toString());
    }

    @Test
    void responsesAreParsedPageByPageAndBadJsonNamesWhatFailed() {
        List<Integer> ids = client.readPages(List.of("[1, 2]", "[3]"), new TypeReference<List<Integer>>() {
        }, "ids");

        assertEquals(List.of(1, 2, 3), ids);
        assertEquals(5, client.read("{\"a\": 5}", JsonNode.class, "a node").path("a").asInt());
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> client.read("{oops", Integer.class, "market orders"));
        assertEquals("Failed to parse market orders", error.getMessage());
        assertEquals("Failed to parse ids", assertThrows(IllegalStateException.class,
                () -> client.readTree("[", "ids")).getMessage());
    }
}
