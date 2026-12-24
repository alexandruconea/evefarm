package com.evefarm.esi;

import com.evefarm.model.Wormhole;
import com.evefarm.model.Wormhole.Size;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScoutApiTest {

    private static String hole(String type, boolean completed, String size) {
        return """
                {"signature_type":"%s","completed":%s,"max_ship_size":"%s","expires_at":"2026-12-25T10:00:00.000Z",
                "out_system_id":31000005,"out_system_name":"Thera","out_signature":"THE-001",
                "in_system_id":30000142,"in_system_name":"Jita","in_signature":"JIT-001"}"""
                .formatted(type, completed, size);
    }

    @Test
    void onlyWormholesWithBothEndsKnownAreRead() throws IOException {
        List<Wormhole> found = ScoutApi.parse("[" + String.join(",", hole("wormhole", true, "xlarge"),
                hole("wormhole", false, "large"), hole("combat", true, "large"), hole("wormhole", true, "new"))
                + "]");

        assertEquals(List.of(new Wormhole(31_000_005L, "Thera", "THE-001", 30_000_142L, "JIT-001", Size.XLARGE,
                Instant.parse("2026-12-25T10:00:00Z")), new Wormhole(31_000_005L, "Thera", "THE-001", 30_000_142L,
                "JIT-001", Size.UNKNOWN, Instant.parse("2026-12-25T10:00:00Z"))), found);
    }

    @Test
    void anAnswerThatIsNotAListIsAFailure() {
        assertThrows(IOException.class, () -> ScoutApi.parse("{\"error\":\"closed\"}"));
    }
}
