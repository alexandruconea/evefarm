package com.evefarm.esi;

import com.evefarm.model.Wormhole;
import com.evefarm.model.Wormhole.Size;
import com.evefarm.util.Http;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ScoutApi {

    private static final String URL = "https://api.eve-scout.com/v2/public/signatures";
    private static final ObjectMapper JSON = new ObjectMapper();

    public List<Wormhole> wormholes() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(URL)).header("User-Agent", EsiConfig.USER_AGENT)
                    .GET().build();
            HttpResponse<String> response = Http.DIRECT.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8), Duration.ofSeconds(20));
            if (response.statusCode() != 200) {
                throw new IllegalStateException("EvE-Scout answered HTTP " + response.statusCode());
            }
            return parse(response.body());
        } catch (IOException e) {
            throw new IllegalStateException("Couldn't reach EvE-Scout", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Couldn't reach EvE-Scout", e);
        }
    }

    static List<Wormhole> parse(String json) throws IOException {
        JsonNode all = JSON.readTree(json);
        if (!all.isArray()) {
            throw new IOException("EvE-Scout sent something else than a list");
        }
        List<Wormhole> found = new ArrayList<>();
        for (JsonNode hole : all) {
            if (hole.path("signature_type").asText().equals("wormhole") && hole.path("completed").asBoolean()
                    && hole.path("expires_at").isTextual()) {
                found.add(new Wormhole(hole.path("out_system_id").asLong(), hole.path("out_system_name").asText(),
                        hole.path("out_signature").asText(), hole.path("in_system_id").asLong(),
                        hole.path("in_signature").asText(), size(hole.path("max_ship_size").asText()),
                        Instant.parse(hole.path("expires_at").asText())));
            }
        }
        return found;
    }

    private static Size size(String name) {
        return Arrays.stream(Size.values()).filter(size -> size.name().equals(name.toUpperCase(Locale.ROOT)))
                .findFirst().orElse(Size.UNKNOWN);
    }
}
