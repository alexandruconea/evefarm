package com.evefarm.auth;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OAuthConfigTest {

    @Test
    void everyPermissionTheAppNeedsIsAskedForAtTheLogin() {
        List<String> needed = List.of(OAuthConfig.LOCATION_SCOPE, OAuthConfig.SHIP_SCOPE, OAuthConfig.MINING_SCOPE,
                OAuthConfig.STANDINGS_SCOPE, OAuthConfig.SKILL_QUEUE_SCOPE, OAuthConfig.BLUEPRINTS_SCOPE,
                OAuthConfig.WAYPOINT_SCOPE);

        assertEquals(needed, needed.stream().filter(OAuthConfig.SCOPES::contains).toList());
        assertEquals(List.of(), OAuthConfig.CORPORATION_SCOPES.stream().filter(OAuthConfig.SCOPES::contains)
                .toList(), "a corporation is read only when you ask for it");
    }
}
