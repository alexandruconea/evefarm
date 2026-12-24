package com.evefarm.esi;

import com.evefarm.util.Http;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class Adam4EveApi {

    private static final String STRUCTURES_URL = "https://static.adam4eve.eu/IDs/playerStructure_IDs.csv";
    private static final Duration SILENCE_LIMIT = Duration.ofSeconds(20);

    public String fetchStructures() {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(STRUCTURES_URL))
                .header("User-Agent", EsiConfig.USER_AGENT)
                .GET()
                .build();
        try {
            HttpResponse<String> response = Http.DIRECT.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), SILENCE_LIMIT);
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Adam4EVE request failed: HTTP " + response.statusCode());
            }
            return response.body();
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("Failed to reach Adam4EVE", e);
        }
    }
}
