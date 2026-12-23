package com.evefarm.util;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(20)
class HttpTest {

    private static final Duration SILENCE = Duration.ofMillis(600);
    private static final Duration PATIENCE = Duration.ofSeconds(15);

    private final CountDownLatch testOver = new CountDownLatch(1);
    private final ExecutorService serverThreads = Executors.newCachedThreadPool();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(serverThreads);
        server.start();
    }

    @AfterEach
    void stopServer() {
        testOver.countDown();
        server.stop(0);
        serverThreads.shutdownNow();
    }

    private HttpRequest serving(HttpHandler handler) {
        server.createContext("/", handler);
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/")).build();
    }

    private void stall() {
        try {
            testOver.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void write(HttpExchange exchange, String text) throws IOException {
        exchange.getResponseBody().write(text.getBytes(StandardCharsets.US_ASCII));
        exchange.getResponseBody().flush();
    }

    private static HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return Http.DIRECT.send(request, HttpResponse.BodyHandlers.ofString(), SILENCE);
    }

    @Test
    void anAnswerThatStopsHalfwayIsGivenUp() {
        HttpRequest request = serving(exchange -> {
            exchange.sendResponseHeaders(200, 100);
            write(exchange, "[1, 2, ");
            stall();
        });

        HttpTimeoutException error = assertThrows(HttpTimeoutException.class, () -> send(request));

        assertTrue(error.getMessage().contains("127.0.0.1"), error.getMessage());
    }

    @Test
    void aServerThatNeverAnswersIsGivenUp() {
        assertThrows(HttpTimeoutException.class, () -> send(serving(exchange -> stall())));
    }

    @Test
    void aSlowAnswerIsReadToTheEndAsLongAsItKeepsComing() throws Exception {
        HttpRequest request = serving(exchange -> {
            exchange.sendResponseHeaders(200, 10);
            for (int i = 0; i < 10; i++) {
                write(exchange, String.valueOf(i));
                pause(150);
            }
            exchange.close();
        });

        assertEquals("0123456789", Http.DIRECT.send(request, HttpResponse.BodyHandlers.ofString(),
                Duration.ofMillis(1_200)).body(), "it takes 1.5 seconds, longer than the allowed silence");
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void theBytesReceivedSoFarAreReportedAndTheLastReportHasThemAll() throws Exception {
        HttpRequest request = serving(exchange -> {
            exchange.sendResponseHeaders(200, 6);
            write(exchange, "abc");
            pause(450);
            write(exchange, "def");
            exchange.close();
        });
        List<Long> reported = new ArrayList<>();

        Http.DIRECT.send(request, HttpResponse.BodyHandlers.ofString(), PATIENCE, reported::add);

        assertTrue(reported.contains(3L), reported.toString());
        assertEquals(6L, reported.getLast());
    }

    @Test
    void whoeverFollowsTheBytesCanStopTheRequest() {
        HttpRequest request = serving(exchange -> stall());

        assertThrows(CancellationException.class, () -> Http.DIRECT.send(request,
                HttpResponse.BodyHandlers.ofString(), Duration.ofMinutes(5), soFar -> {
                    throw new CancellationException();
                }));
    }

    @Test
    void aRefusedConnectionIsStillAConnectException() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            closedPort = socket.getLocalPort();
        }

        assertThrows(ConnectException.class, () -> Http.DIRECT.send(HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + closedPort + "/")).build(),
                HttpResponse.BodyHandlers.ofString(), PATIENCE));
    }

    @Test
    void redirectsAreFollowedOnlyWhereAskedFor() throws Exception {
        server.createContext("/moved", exchange -> {
            exchange.sendResponseHeaders(200, 3);
            write(exchange, "new");
            exchange.close();
        });
        HttpRequest request = serving(exchange -> {
            exchange.getResponseHeaders().add("Location", "/moved");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });

        assertEquals(302, Http.DIRECT.send(request, HttpResponse.BodyHandlers.ofString(), PATIENCE).statusCode());
        assertEquals("new", Http.FOLLOWING_REDIRECTS.send(request, HttpResponse.BodyHandlers.ofString(), PATIENCE)
                .body());
    }
}
