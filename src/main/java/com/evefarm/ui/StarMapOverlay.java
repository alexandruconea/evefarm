package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.desktop.FrontWindow;
import com.evefarm.desktop.GlobalKeys;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlaySettings.Action;
import com.evefarm.ui.StarMapOverlaySettings.Dial;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import com.evefarm.ui.StarMapOverlaySettings.Piece;
import com.evefarm.ui.StarMapOverlaySettings.Size;
import com.evefarm.ui.StarMapOverlaySettings.When;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class StarMapOverlay {

    interface Surroundings {

        StarMap map();

        StarMapLayer layer();

        Live live();

        MyData mine();

        Set<Integer> avoided();

        List<Integer> way(int from);

        Shortcuts shortcuts();

        void forgetWay();

        int example();

        EveCharacter followed();

        Located place();

        boolean notFound();

        List<Located> everyone();

        void followSomebody();

        void needed();

        void warn(String text);
    }

    interface Listening {

        GlobalKeys to(List<KeyStroke> keys, Consumer<KeyStroke> pressed, Consumer<KeyStroke> refused);
    }

    private record Sources(StarMap map, StarMapLayer layer, Live live, MyData mine) {
    }

    private static final int EVE_CHECK_MILLIS = 500;
    private static final double ZOOM_STEP = 1.2;
    private static final int SCROLL_BAR_GAP = 8;

    private final StarMapOverlaySettings settings;
    private final StarMapOverlayWindow window;
    private final Surroundings around;
    private final Listening listening;
    private final Supplier<String> frontTitle;
    private final JToggleButton button = new JToggleButton("Overlay",
            FontAwesome.icon("layer-group", FontAwesome::neutral, 14));
    private final JButton gearButton = new JButton(FontAwesome.icon("gear", FontAwesome::neutral, 14));
    private final JPanel control = new JPanel(new BorderLayout(2, 0));
    private final Timer eveCheck = new Timer(EVE_CHECK_MILLIS, e -> lookForEve());
    private final Set<KeyStroke> refused = new HashSet<>();
    private List<KeyStroke> heard = List.of();
    private GlobalKeys keys;
    private Sources sources;
    private StarMapLook look;
    private StarMapCloseUp closeUp;
    private StarMapOverlayScene scene = StarMapOverlayScene.saying(" ");
    private JDialog dialog;
    private StarMapOverlayPane pane;
    private boolean hidden;
    private boolean inTheWay;
    private boolean typing;
    private boolean eveInFront;
    private boolean othersAsked;

    static StarMapOverlay of(SettingsDao settingsDao, ItemIconService icons, Surroundings around) {
        StarMapOverlaySettings settings = new StarMapOverlaySettings(settingsDao);
        StarMapOverlayWindow window = new StarMapOverlayWindow(settings,
                (pilot, size) -> icons.liveImage(EveImage.portrait(pilot), size));
        return new StarMapOverlay(settings, window, around, GlobalKeys::listen, new FrontWindow()::title);
    }

    StarMapOverlay(StarMapOverlaySettings settings, StarMapOverlayWindow window, Surroundings around,
                   Listening listening, Supplier<String> frontTitle) {
        this.settings = settings;
        this.window = window;
        this.around = around;
        this.listening = listening;
        this.frontTitle = frontTitle;
        button.setFocusable(false);
        button.addActionListener(e -> turn(!settings.isOn() || hidden));
        gearButton.setToolTipText("Choose the size, the place, the shortcuts and what the overlay shows");
        gearButton.setFocusable(false);
        gearButton.addActionListener(e -> openSettings());
        control.add(button, BorderLayout.CENTER);
        control.add(gearButton, BorderLayout.EAST);
        window.onDone(this::moved);
        settings.onChange(this::update);
        describe();
    }

    JComponent control() {
        return control;
    }

    boolean isShown() {
        return window.isShown();
    }

    boolean showsOthers() {
        return isWanted() && settings.shows(Part.OTHERS);
    }

    void start() {
        if (settings.isOn()) {
            if (settings.shows(Part.AT_START)) {
                update();
            } else {
                settings.turn(false);
            }
        }
    }

    void turn(boolean on) {
        hidden = false;
        if (on) {
            inTheWay = false;
            around.followSomebody();
        }
        if (settings.isOn() == on) {
            update();
        } else {
            settings.turn(on);
        }
    }

    private boolean isTheTime() {
        return settings.isOn() && (settings.when() == When.ALWAYS || eveInFront);
    }

    private boolean isWanted() {
        return !inTheWay && (pane != null || isTheTime() && !hidden);
    }

    private void update() {
        watchForEve();
        listen();
        boolean wanted = isWanted();
        boolean asks = showsOthers();
        if (wanted && !window.isShown() || asks && !othersAsked) {
            around.needed();
        }
        othersAsked = asks;
        if (wanted) {
            draw();
        } else {
            window.hide();
        }
        describe();
        if (pane != null) {
            pane.refresh();
        }
    }

    private void draw() {
        scene = scene();
        if (!window.show(scene)) {
            giveUp();
        }
    }

    private void giveUp() {
        inTheWay = true;
        settings.turn(false);
        SwingUtilities.invokeLater(() -> around.warn("The overlay can't be used on this computer, because clicks "
                + "wouldn't pass through it to the game."));
    }

    void refresh() {
        if (window.isShown()) {
            draw();
            if (pane == null) {
                window.raise();
            } else {
                pane.refresh();
            }
        }
    }

    private void describe() {
        KeyStroke show = settings.keys(Action.SHOW);
        button.setSelected(settings.isOn());
        button.setToolTipText("Keep this map above the game and every other window, around the character you follow. "
                + (settings.isOn() && hidden ? "It is hidden now: click to see it again."
                : refused.contains(show) ? GlobalKeys.text(show) + " can't hide it, because another program uses it: "
                + "choose other keys with the button on the right."
                : show == null ? "" : GlobalKeys.text(show) + " hides it and shows it again."));
    }

    private void listen() {
        List<KeyStroke> wanted = isTheTime() && !typing ? Arrays.stream(Action.values()).map(settings::keys)
                .filter(Objects::nonNull).distinct().toList() : List.of();
        if (wanted.equals(heard)) {
            return;
        }
        heard = wanted;
        if (keys != null) {
            keys.close();
        }
        if (!wanted.isEmpty()) {
            refused.clear();
        }
        keys = wanted.isEmpty() ? null : listening.to(wanted,
                pressed -> SwingUtilities.invokeLater(() -> pressed(wanted, pressed)),
                taken -> SwingUtilities.invokeLater(() -> refused(wanted, taken)));
    }

    private void refused(List<KeyStroke> asked, KeyStroke taken) {
        if (asked == heard) {
            refused.add(taken);
            describe();
            if (pane != null) {
                pane.refresh();
            }
        }
    }

    private void pressed(List<KeyStroke> asked, KeyStroke pressed) {
        if (asked == heard) {
            Arrays.stream(Action.values()).filter(action -> pressed.equals(settings.keys(action))).findFirst()
                    .ifPresent(this::act);
        }
    }

    private void act(Action action) {
        Size size = settings.size();
        int zoom = settings.get(size, Dial.ZOOM);
        switch (action) {
            case SHOW -> {
                hidden = !hidden;
                update();
            }
            case SIZE -> settings.choose(size.other());
            case ZOOM_IN -> settings.set(size, Dial.ZOOM, (int) Math.round(zoom * ZOOM_STEP));
            case ZOOM_OUT -> settings.set(size, Dial.ZOOM, (int) Math.round(zoom / ZOOM_STEP));
        }
    }

    private void watchForEve() {
        boolean needed = settings.isOn() && settings.when() == When.OVER_EVE;
        if (needed && !eveCheck.isRunning()) {
            eveInFront = isEve(frontTitle.get());
            eveCheck.start();
        } else if (!needed) {
            eveCheck.stop();
        }
    }

    private void lookForEve() {
        boolean now = isEve(frontTitle.get());
        if (now != eveInFront) {
            eveInFront = now;
            update();
        }
    }

    static boolean isEve(String title) {
        return title.equals("EVE") || title.startsWith("EVE - ");
    }

    private StarMapOverlayScene scene() {
        StarMap map = around.map();
        if (map.isEmpty()) {
            return StarMapOverlayScene.saying("Opening the map...");
        }
        EveCharacter pilot = around.followed();
        Located place = around.place();
        int here = system(map, place);
        List<Integer> way = here < 0 ? List.of() : around.way(here);
        if (here < 0 && pane != null) {
            here = around.example();
        }
        if (here < 0) {
            return StarMapOverlayScene.saying(reason(pilot, place, around.notFound()));
        }
        long me = pilot == null ? 0 : pilot.characterId();
        Map<Integer, List<Long>> others = new HashMap<>();
        for (Located other : around.everyone()) {
            int system = system(map, other);
            if (system >= 0 && other.character().characterId() != me) {
                others.computeIfAbsent(system, i -> new ArrayList<>()).add(other.character().characterId());
            }
        }
        if (closeUp == null || closeUp.map() != map) {
            closeUp = new StarMapCloseUp(map);
        }
        return StarMapOverlayScene.of(closeUp, look(map), here, way, around.shortcuts(), around.avoided(),
                new Crew(me, others), around.live(), settings);
    }

    private static int system(StarMap map, Located place) {
        return place == null || place.systemId() == null ? -1 : map.indexOf(place.systemId());
    }

    static String reason(EveCharacter pilot, Located place, boolean notFound) {
        if (pilot == null) {
            return "Choose who to follow, above the map in Isolated Tech";
        }
        String name = pilot.characterName();
        if (place != null && !place.allowed()) {
            return "To see where " + name + " is, add them again: File > Characters... > Add Character...";
        }
        if (place != null && place.systemId() != null) {
            return name + " is in a system no stargate leads to";
        }
        return notFound ? "Couldn't read where " + name + " is. Trying again..." : "Reading where " + name + " is...";
    }

    private StarMapLook look(StarMap map) {
        Sources now = new Sources(map, settings.color().orElse(around.layer()), around.live(), around.mine());
        if (!now.equals(sources)) {
            sources = now;
            look = StarMapLook.of(now.layer(), map, now.live(), now.mine(), StarMapOverlayScene.COLORS);
        }
        return look;
    }

    private void openSettings() {
        if (dialog != null) {
            dialog.toFront();
            return;
        }
        pane = new StarMapOverlayPane(settings, new PaneActions());
        dialog = new JDialog(SwingUtilities.getWindowAncestor(control), "Map Overlay");
        JButton usual = new JButton("Defaults", Icons.CLEAR);
        usual.setToolTipText("Put everything here back as it was at first");
        usual.addActionListener(e -> settings.reset());
        JScrollPane scroll = new JScrollPane(pane, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        Dialogs.fill(dialog, scroll, UiColors.mutedLabel("The overlay stays visible while this window is open."),
                Dialogs.closing(dialog, usual, Dialogs.close(dialog)));
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                settingsClosed();
            }
        });
        dialog.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentMoved(ComponentEvent e) {
                window.leaveFree(dialog);
            }

            @Override
            public void componentResized(ComponentEvent e) {
                window.leaveFree(dialog);
            }
        });
        window.leaveFree(dialog);
        update();
        dialog.setResizable(false);
        dialog.pack();
        Rectangle screen = WindowChrome.usableScreenBounds(dialog);
        if (dialog.getHeight() > screen.height) {
            dialog.setSize(dialog.getWidth() + scroll.getVerticalScrollBar().getPreferredSize().width
                    + 2 * SCROLL_BAR_GAP, screen.height);
        }
        dialog.setLocationRelativeTo(dialog.getOwner());
        dialog.setLocation(beside(window.bounds(), dialog.getBounds(), screen));
        dialog.setVisible(true);
    }

    static Point beside(Rectangle overlay, Rectangle dialog, Rectangle screen) {
        int x = !dialog.intersects(overlay) ? dialog.x : overlay.getCenterX() <= screen.getCenterX()
                ? overlay.x + overlay.width : overlay.x - dialog.width;
        return new Point(within(x, dialog.width, screen.x, screen.width),
                within(dialog.y, dialog.height, screen.y, screen.height));
    }

    private static int within(int at, int length, int start, int room) {
        return Math.max(start, Math.min(at, start + room - length));
    }

    private void settingsClosed() {
        dialog = null;
        pane = null;
        typing = false;
        window.leaveFree(null);
        settings.save();
        update();
    }

    private void moved() {
        window.move(false);
        pane.refresh();
        dialog.setVisible(true);
    }

    private final class PaneActions implements StarMapOverlayPane.Actions {

        @Override
        public void turn(boolean on) {
            StarMapOverlay.this.turn(on);
        }

        @Override
        public void move() {
            dialog.setVisible(false);
            window.move(true);
        }

        @Override
        public Point spot(Piece piece) {
            return window.spot(piece);
        }

        @Override
        public void typing(boolean on) {
            typing = on;
            listen();
        }

        @Override
        public boolean isRefused(KeyStroke pressed) {
            return refused.contains(pressed);
        }

        @Override
        public boolean hasWay() {
            return !scene.way().isEmpty();
        }

        @Override
        public void clearWay() {
            around.forgetWay();
        }
    }
}
