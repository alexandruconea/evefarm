package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.StarSystem;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import java.util.List;

final class StarMapAutopilot {

    private static final String ADD_A_CHARACTER = " (File > Characters... > Add Character...)";

    private final AutopilotService service;
    private final SettingsDao settingsDao;
    private final ItemIconService icons;
    private final StarMapView view;
    private final CharacterCombo pilotCombo;
    private final JComponent chooser;
    private boolean filling;

    StarMapAutopilot(AutopilotService service, CharacterService characterService, SettingsDao settingsDao,
                     ItemIconService icons, StarMapView view) {
        this.service = service;
        this.settingsDao = settingsDao;
        this.icons = icons;
        this.view = view;
        pilotCombo = new CharacterCombo(characterService);
        pilotCombo.setToolTipText("The character who gets the destinations and the waypoints you set from the map. "
                + "They have to be in the game.");
        pilotCombo.addActionListener(e -> remember());
        chooser = WrapFlowLayout.group(new JLabel("Destination for:"), pilotCombo);
        chooser.setVisible(false);
    }

    JComponent chooser() {
        return chooser;
    }

    void reload() {
        filling = true;
        try {
            pilotCombo.reload(true);
            String chosen = settingsDao.getOrDefault(SettingsDao.STAR_MAP_DESTINATION_FOR, "");
            if (chosen.matches("\\d{1,18}")) {
                pilotCombo.find(Long.parseLong(chosen))
                        .ifPresent(character -> pilotCombo.setSelectedItem(character.characterName()));
            }
        } finally {
            filling = false;
        }
        chooser.setVisible(pilotCombo.getItemCount() > 0);
    }

    private void remember() {
        EveCharacter pilot = pilotCombo.selectedCharacter();
        if (!filling && pilot != null) {
            settingsDao.set(SettingsDao.STAR_MAP_DESTINATION_FOR, String.valueOf(pilot.characterId()));
        }
    }

    void setDestination(long place, String name) {
        send("destination " + name, List.of(place), true);
    }

    void addWaypoint(long place, String name) {
        send("waypoint " + name, List.of(place), false);
    }

    void setRoute(List<StarSystem> route) {
        send("route to " + route.getLast().name() + ", " + StarMapLook.systems(route.size() - 1),
                route.stream().skip(1).map(StarSystem::id).toList(), true);
    }

    private void send(String what, List<Long> stops, boolean clearOthers) {
        EveCharacter pilot = pilotCombo.selectedCharacter();
        if (pilot == null) {
            warn("Add a character first" + ADD_A_CHARACTER + ".");
            return;
        }
        String name = pilot.characterName();
        Icon portrait = icons.liveImage(EveImage.portrait(pilot.characterId()), ItemIconService.RENDER_SIZE);
        view.notice().say(portrait, "Sending to the game: " + what, "For " + name);
        BackgroundLoader.load(() -> service.send(pilot.characterId(), stops, clearOthers), sent -> {
            if (sent < stops.size()) {
                failed("Only " + sent + " of the " + stops.size() + " systems of the route reached the game. Try "
                        + "again in a minute.");
            } else {
                view.notice().say(portrait, "Sent to the game: " + what, name + " has to be in the game to get it");
            }
        }, "a destination into the game", failure -> failed(reason(failure, name)));
    }

    private void failed(String text) {
        view.notice().leave();
        warn(text);
    }

    private void warn(String text) {
        JOptionPane.showMessageDialog(view, text, "Map", JOptionPane.WARNING_MESSAGE);
    }

    static String reason(Throwable failure, String name) {
        Throwable reason = failure;
        while (reason.getCause() != null) {
            reason = reason.getCause();
        }
        if (reason instanceof EsiException esi && (esi.statusCode() == 401 || esi.statusCode() == 403)) {
            return "EVE doesn't let Isolated Tech set the destination of " + name + ". Add " + name + " again"
                    + ADD_A_CHARACTER + ".";
        }
        return DataUpdater.describe(reason);
    }
}
