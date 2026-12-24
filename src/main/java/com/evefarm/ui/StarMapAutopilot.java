package com.evefarm.ui;

import com.evefarm.esi.EsiException;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.StarSystem;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Consumer;

final class StarMapAutopilot {

    interface Sent {

        void sent(long character, List<Long> places, boolean clearOthers);
    }

    private static final String ADD_A_CHARACTER = " (File > Characters... > Add Character...)";

    private static final int LONGEST_COLUMN = 20;

    private final AutopilotService service;
    private final CharacterService characterService;
    private final ItemIconService icons;
    private final StarMapView view;
    private final Sent listener;
    private List<EveCharacter> pilots = List.of();

    StarMapAutopilot(AutopilotService service, CharacterService characterService, ItemIconService icons,
                     StarMapView view, Sent listener) {
        this.service = service;
        this.characterService = characterService;
        this.icons = icons;
        this.view = view;
        this.listener = listener;
    }

    boolean reload() {
        List<EveCharacter> before = pilots;
        pilots = characterService.listCharactersMainFirst();
        return !pilots.equals(before);
    }

    JMenuItem destinationItem(long place, String name) {
        return item("Set Destination", destination(place, name));
    }

    JMenuItem waypointItem(long place, String name) {
        return item("Add Waypoint", waypoint(place, name));
    }

    void setDestination(JComponent button, long place, String name) {
        choose(button, destination(place, name));
    }

    void addWaypoint(JComponent button, long place, String name) {
        choose(button, waypoint(place, name));
    }

    void setRoute(JComponent button, List<StarSystem> route) {
        choose(button, pilot -> send(pilot, "route to " + route.getLast().name() + ", "
                + StarMapLook.systems(route.size() - 1), route.stream().skip(1).map(StarSystem::id).toList(), true));
    }

    private Consumer<EveCharacter> destination(long place, String name) {
        return pilot -> send(pilot, "destination " + name, List.of(place), true);
    }

    private Consumer<EveCharacter> waypoint(long place, String name) {
        return pilot -> send(pilot, "waypoint " + name, List.of(place), false);
    }

    private JMenuItem item(String text, Consumer<EveCharacter> send) {
        if (pilots.size() > 1) {
            JMenu menu = new JMenu(text);
            fill(menu.getPopupMenu(), send);
            return menu;
        }
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> sendToTheOnlyOne(send));
        return item;
    }

    private void choose(JComponent button, Consumer<EveCharacter> send) {
        if (pilots.size() > 1) {
            JPopupMenu menu = new JPopupMenu();
            fill(menu, send);
            menu.show(button, 0, button.getHeight());
        } else {
            sendToTheOnlyOne(send);
        }
    }

    private void sendToTheOnlyOne(Consumer<EveCharacter> send) {
        if (pilots.isEmpty()) {
            warn("Add a character first" + ADD_A_CHARACTER + ".");
        } else {
            send.accept(pilots.getFirst());
        }
    }

    private void fill(JPopupMenu menu, Consumer<EveCharacter> send) {
        if (pilots.size() > LONGEST_COLUMN) {
            menu.setLayout(new GridLayout(0, Math.ceilDiv(pilots.size(), LONGEST_COLUMN)));
        }
        for (EveCharacter pilot : pilots) {
            JMenuItem item = new JMenuItem(pilot.characterName(), portrait(pilot));
            item.addActionListener(e -> send.accept(pilot));
            menu.add(item);
        }
    }

    private Icon portrait(EveCharacter pilot) {
        return icons.liveImage(EveImage.portrait(pilot.characterId()), ItemIconService.RENDER_SIZE);
    }

    private void send(EveCharacter pilot, String what, List<Long> stops, boolean clearOthers) {
        String name = pilot.characterName();
        Icon portrait = portrait(pilot);
        view.notice().say(portrait, "Sending to the game: " + what, "For " + name);
        BackgroundLoader.load(() -> service.send(pilot.characterId(), stops, clearOthers), sent -> {
            listener.sent(pilot.characterId(), stops.subList(0, sent), clearOthers);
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
