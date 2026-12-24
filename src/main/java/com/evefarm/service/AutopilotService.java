package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.OAuthConfig;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.esi.AutopilotApi;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class AutopilotService {

    private static final Logger LOG = Logger.getLogger(AutopilotService.class.getName());

    private final AuthService authService;
    private final CharacterDao characterDao;
    private final AutopilotApi autopilotApi;
    private final Lock inTurn = new ReentrantLock(true);

    public AutopilotService(AuthService authService, CharacterDao characterDao, AutopilotApi autopilotApi) {
        this.authService = authService;
        this.characterDao = characterDao;
        this.autopilotApi = autopilotApi;
    }

    public int send(long characterId, List<Long> stops, boolean clearOthers) {
        CharacterScopes.require(characterDao, characterId, OAuthConfig.WAYPOINT_SCOPE, "set its destination");
        int sent = 0;
        inTurn.lock();
        try {
            for (long stop : stops) {
                autopilotApi.addWaypoint(stop, clearOthers && sent == 0,
                        authService.getValidAccessToken(characterId));
                sent++;
            }
        } catch (RuntimeException e) {
            if (sent == 0) {
                throw e;
            }
            LOG.log(Level.WARNING, "Only " + sent + " of " + stops.size() + " waypoints were sent", e);
        } finally {
            inTurn.unlock();
        }
        return sent;
    }
}
