package com.evefarm.esi;

import com.evefarm.util.Http;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class EsiHttpClient {

    private static final Logger LOG = Logger.getLogger(EsiHttpClient.class.getName());
    private static final int LOW_ERROR_BUDGET_THRESHOLD = 5;
    private static final int DEFAULT_RETRY_AFTER_SECONDS = 5;
    private static final int MAX_RETRY_AFTER_SECONDS = 60;
    private static final int PAGED_READ_ATTEMPTS = 3;
    private static final Duration SILENCE_LIMIT = Duration.ofSeconds(20);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger errorLimitRemain = new AtomicInteger(100);
    private final AtomicInteger errorLimitResetSeconds = new AtomicInteger(0);
    private final String baseUrl;
    private final IntConsumer sleeper;
    private final Duration silenceLimit;

    public EsiHttpClient() {
        this(EsiConfig.BASE_URL, EsiHttpClient::sleepSeconds, SILENCE_LIMIT);
    }

    EsiHttpClient(String baseUrl, IntConsumer sleeper, Duration silenceLimit) {
        this.baseUrl = baseUrl;
        this.sleeper = sleeper;
        this.silenceLimit = silenceLimit;
    }

    public <T> T read(String json, Class<T> type, String what) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse " + what, e);
        }
    }

    public <T> T read(String json, TypeReference<T> type, String what) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse " + what, e);
        }
    }

    public <T> List<T> readPages(List<String> pages, TypeReference<List<T>> type, String what) {
        List<T> result = new ArrayList<>();
        for (String page : pages) {
            result.addAll(read(page, type, what));
        }
        return result;
    }

    public JsonNode readTree(String json, String what) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse " + what, e);
        }
    }

    public String get(String path, String accessTokenOrNull, Map<String, String> query) {
        return send(buildRequest("GET", path, accessTokenOrNull, query, null));
    }

    public Cached getCached(String path, String accessTokenOrNull, Map<String, String> query) {
        HttpResponse<String> response = sendRaw(buildRequest("GET", path, accessTokenOrNull, query, null));
        return cached(response.body(), httpDate(response.headers().firstValue("Date")),
                httpDate(response.headers().firstValue("Last-Modified")),
                httpDate(response.headers().firstValue("Expires")));
    }

    static Cached cached(String body, Instant served, Instant lastModified, Instant expires) {
        Duration age = served == null || lastModified == null || lastModified.isAfter(served) ? Duration.ZERO
                : Duration.between(lastModified, served);
        Duration freshFor = served == null || expires == null ? null
                : expires.isAfter(served) ? Duration.between(served, expires) : Duration.ZERO;
        return new Cached(body, age, freshFor);
    }

    public record Cached(String body, Duration age, Duration freshFor) {
    }

    static Instant httpDate(Optional<String> header) {
        try {
            return header.map(value -> ZonedDateTime.parse(value.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant()).orElse(null);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public String postJson(String path, String accessTokenOrNull, Object body) {
        try {
            String json = objectMapper.writeValueAsString(body);
            return send(buildRequest("POST", path, accessTokenOrNull, Map.of(), json));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to serialize ESI request body", e);
        }
    }

    public void post(String path, String accessToken, Map<String, String> query) {
        send(buildRequest("POST", path, accessToken, query, null));
    }

    public List<String> getAllPages(String path, String accessTokenOrNull, Map<String, String> query) {
        for (int attempt = 1; ; attempt++) {
            List<String> pages = new ArrayList<>();
            Map<String, String> pageQuery = new HashMap<>(query);
            pageQuery.put("page", "1");
            HttpResponse<String> first = sendRaw(buildRequest("GET", path, accessTokenOrNull, pageQuery, null));
            pages.add(first.body());
            Optional<String> snapshot = first.headers().firstValue("Last-Modified");
            boolean sameSnapshot = true;

            int totalPages = intHeader(first, "X-Pages").orElse(1);
            for (int page = 2; page <= totalPages; page++) {
                pageQuery.put("page", String.valueOf(page));
                HttpResponse<String> response = sendRaw(buildRequest("GET", path, accessTokenOrNull, pageQuery, null));
                pages.add(response.body());
                if (snapshot.isPresent() && !snapshot.equals(response.headers().firstValue("Last-Modified"))) {
                    sameSnapshot = false;
                }
            }
            if (sameSnapshot || attempt == PAGED_READ_ATTEMPTS) {
                return pages;
            }
            LOG.info("ESI refreshed " + path + " while its pages were being read; reading them again");
        }
    }

    private HttpRequest buildRequest(String method, String path, String accessTokenOrNull,
                                      Map<String, String> query, String jsonBodyOrNull) {
        String queryString = query.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&"));
        String url = queryString.isBlank() ? baseUrl + path : baseUrl + path + "?" + queryString;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("User-Agent", EsiConfig.USER_AGENT)
                .header("Accept", "application/json")
                .header("X-Compatibility-Date", EsiConfig.COMPATIBILITY_DATE);
        if (accessTokenOrNull != null) {
            builder.header("Authorization", "Bearer " + accessTokenOrNull);
        }
        if (jsonBodyOrNull != null) {
            builder.header("Content-Type", "application/json");
        }
        if ("POST".equals(method)) {
            builder.POST(jsonBodyOrNull == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(jsonBodyOrNull));
        } else {
            builder.GET();
        }
        return builder.build();
    }

    private String send(HttpRequest request) {
        return sendRaw(request).body();
    }

    private HttpResponse<String> sendRaw(HttpRequest request) {
        backoffIfBudgetLow();
        HttpResponse<String> response = sendOnce(request);

        if (response.statusCode() == 420) {
            int waitSeconds = Math.max(1, errorLimitResetSeconds.get());
            LOG.warning("ESI error limit hit (420); backing off for " + waitSeconds + "s");
            sleeper.accept(waitSeconds);
            response = sendOnce(request);
        } else if (response.statusCode() == 429) {
            int waitSeconds = retryAfterSeconds(response.headers().firstValue("Retry-After"));
            LOG.warning("ESI rate limit hit (429); retrying in " + waitSeconds + "s");
            sleeper.accept(waitSeconds);
            response = sendOnce(request);
        }

        if (response.statusCode() / 100 != 2) {
            throw new EsiException(response.statusCode(), response.body());
        }
        return response;
    }

    private HttpResponse<String> sendOnce(HttpRequest request) {
        try {
            HttpResponse<String> response = Http.DIRECT.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), silenceLimit);
            trackErrorBudget(response);
            return response;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("Failed to reach ESI at " + request.uri(), e);
        }
    }

    static int retryAfterSeconds(Optional<String> retryAfterHeader) {
        try {
            int seconds = retryAfterHeader.map(String::trim).map(Integer::parseInt)
                    .orElse(DEFAULT_RETRY_AFTER_SECONDS);
            return Math.max(1, Math.min(seconds, MAX_RETRY_AFTER_SECONDS));
        } catch (NumberFormatException e) {
            return DEFAULT_RETRY_AFTER_SECONDS;
        }
    }

    private void trackErrorBudget(HttpResponse<String> response) {
        intHeader(response, "X-Esi-Error-Limit-Remain").ifPresent(errorLimitRemain::set);
        intHeader(response, "X-Esi-Error-Limit-Reset").ifPresent(errorLimitResetSeconds::set);
    }

    private static Optional<Integer> intHeader(HttpResponse<String> response, String name) {
        try {
            return response.headers().firstValue(name).map(String::trim).map(Integer::valueOf);
        } catch (NumberFormatException e) {
            LOG.fine("Ignoring the unreadable ESI header " + name);
            return Optional.empty();
        }
    }

    private void backoffIfBudgetLow() {
        if (errorLimitRemain.get() < LOW_ERROR_BUDGET_THRESHOLD && errorLimitResetSeconds.get() > 0) {
            LOG.log(Level.WARNING, "ESI error budget low ({0}); pausing {1}s",
                    new Object[]{errorLimitRemain.get(), errorLimitResetSeconds.get()});
            sleeper.accept(errorLimitResetSeconds.get());
        }
    }

    private static void sleepSeconds(int seconds) {
        if (seconds <= 0) {
            return;
        }
        try {
            Thread.sleep(Duration.ofSeconds(seconds));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
