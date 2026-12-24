package com.evefarm.esi;

import java.util.Map;

public final class AutopilotApi {

    private final EsiHttpClient client;

    public AutopilotApi(EsiHttpClient client) {
        this.client = client;
    }

    public void addWaypoint(long destinationId, boolean clearOthers, String accessToken) {
        client.post("/ui/autopilot/waypoint/", accessToken, Map.of(
                "add_to_beginning", "false",
                "clear_other_waypoints", String.valueOf(clearOthers),
                "destination_id", String.valueOf(destinationId)));
    }
}
