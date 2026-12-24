package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.AgentDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.AgentRow;
import com.evefarm.model.EveCharacter;
import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.service.AgentImportService;
import com.evefarm.service.AutopilotService;
import com.evefarm.service.CharacterLocationService;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.CharacterService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.service.JumpPlanner;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.JumpService;
import com.evefarm.service.RoutePlanner;
import com.evefarm.service.RoutePlanner.Preference;
import com.evefarm.service.StarMapLiveService;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.service.WormholeService;
import com.evefarm.ui.StarMapFacts.Fact;
import com.evefarm.ui.StarMapHistory.Place;
import com.evefarm.util.Browser;
import com.evefarm.util.DateUtil;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class StarMapPanel extends TabPanel {

    private static final int REFRESH_MILLIS = 60_000;
    private static final int SUGGESTIONS = 12;
    private static final int SIDE_WIDTH = 296;
    private static final long JITA = 30_000_142L;
    private static final StarMap NOTHING = new StarMap(List.of(), List.of(), List.of());

    private final StarMapService mapService;
    private final StarMapLiveService liveService;
    private final WormholeService wormholeService;
    private final CharacterLocationService locationService;
    private final ItemIconService icons;
    private final AgentDao agentDao;
    private final AgentImportService agentImportService;
    private final SettingsDao settingsDao;

    private final JButton backButton = wayButton(Icons.PREVIOUS);
    private final JButton forwardButton = wayButton(Icons.NEXT);
    private final JTextField searchField = new JTextField(20);
    private final JComboBox<StarMapLayer> layerCombo = new JComboBox<>(StarMapLayer.values());
    private final JCheckBox charactersCheck = new JCheckBox("My characters");
    private final JCheckBox wormholesCheck = new JCheckBox("Thera and Turnur");
    private final JButton avoidButton = new JButton("Avoid", FontAwesome.icon("ban", FontAwesome::neutral, 14));
    private final StarMapAvoidedPane avoidedPane = new StarMapAvoidedPane(new AvoidActions());
    private final Popover avoidMenu = new Popover(avoidButton, avoidedPane);
    private final JButton rangeButton = new JButton(FontAwesome.icon("xmark", FontAwesome::neutral, 12));
    private final JLabel statusLabel = UiColors.mutedLabel(" ");
    private final StarMapView view = new StarMapView(this::factsUnderPointer, this::cardOf, new ViewActions());
    private final StarMapAutopilot autopilot;
    private final StarMapFollower follower;
    private final StarMapOverlay overlay;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel layerLabel = new JLabel(" ");
    private final StarMapList ranking = new StarMapList(this::choose);
    private final StarMapStations stations;
    private final StarMapSystemPane systemPane;
    private final StarMapRoutePane routePane = new StarMapRoutePane(new RouteActions());
    private final StarMapJumpPane jumpPane;
    private final StarMapJumps jumps;

    private final AtomicInteger liveGeneration = new AtomicInteger();
    private final AtomicInteger wormholesGeneration = new AtomicInteger();
    private final AtomicInteger mineGeneration = new AtomicInteger();
    private final AtomicInteger pilotsGeneration = new AtomicInteger();
    private final AtomicInteger agentGeneration = new AtomicInteger();
    private final StarMapHistory history = new StarMapHistory();
    private final StarMapRoute route = new StarMapRoute();
    private final StarMapGoals goals = new StarMapGoals();
    private final StarMapColors colors = StarMapColors.ofTheme();
    private StarMap map = NOTHING;
    private Live live = Live.NONE;
    private WormholeService.Found wormholes = WormholeService.Found.NOTHING;
    private Shortcuts shortcuts = Shortcuts.NONE;
    private MyData mine = MyData.NONE;
    private List<Located> located = List.of();
    private Located followed;
    private boolean followingBegins;
    private boolean notFound;
    private Map<Integer, List<StarMapView.Pilot>> pilots = Map.of();
    private List<String> notAllowed = List.of();
    private int selected = -1;
    private Long wantedAgent;
    private StarMapCamera.Spot arrival = StarMapCamera.Spot.WHOLE_MAP;
    private boolean opening;
    private boolean jumping;

    public StarMapPanel(AppContext appContext, LongConsumer showInAgents) {
        this(appContext.starMapService, appContext.starMapLiveService, appContext.wormholeService,
                appContext.characterLocationService, appContext.agentDao, appContext.agentImportService,
                appContext.jumpService, appContext.autopilotService, appContext.characterService,
                appContext.itemIconService, appContext.settingsDao, showInAgents);
    }

    StarMapPanel(StarMapService mapService, StarMapLiveService liveService, WormholeService wormholeService,
                 CharacterLocationService locationService, AgentDao agentDao, AgentImportService agentImportService,
                 JumpService jumpService, AutopilotService autopilotService, CharacterService characterService,
                 ItemIconService icons, SettingsDao settingsDao, LongConsumer showInAgents) {
        super(new BorderLayout());
        this.mapService = mapService;
        this.liveService = liveService;
        this.wormholeService = wormholeService;
        this.locationService = locationService;
        this.icons = icons;
        this.agentDao = agentDao;
        this.agentImportService = agentImportService;
        this.settingsDao = settingsDao;
        autopilot = new StarMapAutopilot(autopilotService, characterService, icons, view, this::sent);
        follower = new StarMapFollower(locationService, characterService, settingsDao, this::isWatched, this::followed,
                this::followAnew);
        overlay = StarMapOverlay.of(settingsDao, icons, surroundings());
        stations = new StarMapStations(icons, this::agentsAt, showInAgents, autopilot);
        systemPane = new StarMapSystemPane(new SystemActions(), stations);
        jumpPane = new StarMapJumpPane(jumpService, icons, settingsDao, this::facts, this::pilotsIn,
                new JumpActions());
        jumps = jumpPane.jumps();
        buildUi();
        restoreChoices();
        listen();
        layerLabel.setText(layer().rankingTitle());
        layerCombo.setToolTipText(layer().description());
        showRoute();
        showWays();
        new Timer(REFRESH_MILLIS, e -> refreshWhileOpen()).start();
    }

    private void buildUi() {
        Inputs.search(searchField, "Find a system, constellation or region");
        layerCombo.setMaximumRowCount(StarMapLayer.values().length);
        charactersCheck.setToolTipText("Show where your characters are. Isolated Tech asks EVE once a minute, only "
                + "while the map or its overlay is open.");
        wormholesCheck.setToolTipText("Show the wormholes of Thera and Turnur on the map. While the map or "
                + "its overlay is open, they are read from eve-scout.com every 5 minutes.");
        avoidButton.setToolTipText("See and change the systems your routes avoid");
        avoidButton.setFocusable(false);
        rangeButton.putClientProperty("JButton.buttonType", "roundRect");
        rangeButton.setHorizontalTextPosition(SwingConstants.LEADING);
        rangeButton.setFocusable(false);
        rangeButton.setVisible(false);
        JPanel toolbar = new JPanel(new WrapFlowLayout(8, 6));
        toolbar.add(ButtonSizing.row(2, backButton, forwardButton));
        toolbar.add(searchField);
        toolbar.add(WrapFlowLayout.group(new JLabel("Show:"), layerCombo));
        toolbar.add(charactersCheck);
        toolbar.add(wormholesCheck);
        toolbar.add(follower.chooser());
        toolbar.add(overlay.control());
        toolbar.add(avoidButton);
        toolbar.add(rangeButton);

        Titles.bold(layerLabel);
        layerLabel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        JPanel rankingPane = new JPanel(new BorderLayout(0, 8));
        rankingPane.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        rankingPane.add(layerLabel, BorderLayout.NORTH);
        rankingPane.add(ranking.scrolling(), BorderLayout.CENTER);

        tabs.addTab("Ranking", rankingPane);
        tabs.addTab("System", systemPane);
        tabs.addTab("Route", routePane);
        tabs.addTab("Jump", jumpPane);
        tabs.setPreferredSize(new Dimension(SIDE_WIDTH, 100));

        view.setBorder(new RoundedEdge(colors.border()));
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        center.add(view, BorderLayout.CENTER);
        center.add(new ResizableSide(tabs, SIDE_WIDTH, settingsDao, SettingsDao.STAR_MAP_SIDE_WIDTH),
                BorderLayout.EAST);

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        add(toolbar, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    private static JButton wayButton(Icon icon) {
        JButton button = new JButton(icon);
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.setFocusable(false);
        return button;
    }

    private void restoreChoices() {
        settingsDao.getEnum(SettingsDao.STAR_MAP_LAYER, StarMapLayer.class).ifPresent(layerCombo::setSelectedItem);
        settingsDao.getEnum(SettingsDao.STAR_MAP_ROUTE, Preference.class).ifPresent(route::prefer);
        charactersCheck.setSelected("true".equals(settingsDao.getOrDefault(SettingsDao.STAR_MAP_CHARACTERS, "false")));
        wormholesCheck.setSelected("true".equals(settingsDao.getOrDefault(SettingsDao.STAR_MAP_WORMHOLES, "false")));
        savedIds(SettingsDao.STAR_MAP_AVOIDED).forEach(route::avoid);
        savedIds(SettingsDao.STAR_MAP_ROUTE_HUBS).forEach(hub -> route.use(hub, true));
    }

    private Stream<Long> savedIds(String key) {
        return Arrays.stream(settingsDao.getOrDefault(key, "").split(",")).filter(id -> id.matches("\\d{1,18}"))
                .map(Long::valueOf);
    }

    private void saveIds(String key, Set<Long> ids) {
        settingsDao.set(key, ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    private void listen() {
        SuggestionPopup.install(searchField, InlineCompletion.Use.SEARCH, text -> map.suggest(text, SUGGESTIONS),
                StarMap.Place::name, StarMap.Place::detail);
        searchField.addActionListener(e -> search());
        layerCombo.addActionListener(e -> {
            settingsDao.set(SettingsDao.STAR_MAP_LAYER, layer().name());
            showLayer();
            tabs.setSelectedIndex(0);
        });
        charactersCheck.addActionListener(e -> {
            settingsDao.set(SettingsDao.STAR_MAP_CHARACTERS, String.valueOf(charactersCheck.isSelected()));
            loadPilots();
        });
        wormholesCheck.addActionListener(e -> {
            settingsDao.set(SettingsDao.STAR_MAP_WORMHOLES, String.valueOf(wormholesCheck.isSelected()));
            showRoute();
            showSystem();
            loadWormholes(() -> {
            });
        });
        avoidButton.addActionListener(e -> {
            avoidMenu.toggle();
            avoidedPane.startTyping();
        });
        rangeButton.addActionListener(e -> systemPane.turnJumpRangeOff());
        tabs.addChangeListener(e -> tabOpened());
        agentImportService.addImportListener(() -> SwingUtilities.invokeLater(stations::readAgents));
        way(backButton, KeyEvent.VK_LEFT, this::goBack);
        way(forwardButton, KeyEvent.VK_RIGHT, this::goForward);
    }

    private void way(JButton button, int key, Runnable move) {
        button.addActionListener(e -> move.run());
        KeyStroke stroke = KeyStroke.getKeyStroke(key, InputEvent.ALT_DOWN_MASK);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(stroke, stroke);
        getActionMap().put(stroke, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                move.run();
            }
        });
    }

    private void search() {
        List<StarMap.Place> found = map.suggest(searchField.getText(), 1);
        if (!found.isEmpty()) {
            choose(map.systemsOf(found.getFirst()));
        } else if (!map.isEmpty() && !searchField.getText().isBlank()) {
            Inputs.reject(searchField, "There is no system, constellation or region with this name");
        }
    }

    private StarMapLayer layer() {
        return (StarMapLayer) layerCombo.getSelectedItem();
    }

    @Override
    void onOpenedAtStart() {
        onShown();
    }

    @Override
    void onShown() {
        reloadCharacters();
        if (map.isEmpty()) {
            openMap();
        } else {
            loadMyData();
            refreshLive();
            follower.ask();
        }
        loadFleet();
    }

    void startOverlay() {
        overlay.start();
    }

    void closeOverlay() {
        overlay.turn(false);
    }

    StarMapOverlay.Surroundings surroundings() {
        return new OverlaySurroundings();
    }

    private boolean isWatched() {
        return isShowing() || overlay.isShown();
    }

    private void reloadCharacters() {
        if (autopilot.reload()) {
            stations.rebuild();
        }
        follower.reload();
    }

    private void loadFleet() {
        if (isJumpTabOpen()) {
            jumpPane.load();
        }
    }

    private boolean isJumpTabOpen() {
        return tabs.getSelectedComponent() == jumpPane;
    }

    private void tabOpened() {
        jumping = isJumpTabOpen() || jumping && tabs.getSelectedComponent() != routePane;
        loadFleet();
        showRoute();
        showSystem();
    }

    @Override
    void refreshCharacterFilter() {
        reloadCharacters();
        if (isWatched() && !map.isEmpty()) {
            loadMyData();
            loadPilots();
            follower.ask();
        }
    }

    @Override
    void onDataUpdated(boolean selectedTab) {
        if ((selectedTab || overlay.isShown()) && !map.isEmpty()) {
            loadMyData();
            loadFleet();
        }
    }

    private void openMap() {
        if (opening) {
            return;
        }
        opening = true;
        view.showMessage("Opening the map...");
        BackgroundLoader.load(mapService::saved, saved -> {
            if (saved.isEmpty()) {
                view.showMessage("Downloading the map of New Eden (about 5 MB, once a month)...");
            } else {
                use(saved);
            }
            BackgroundLoader.load(mapService::refreshIfStale, fresh -> {
                opening = false;
                fresh.ifPresent(this::use);
            }, "the star map", failure -> openingFailed());
        }, "the saved star map", failure -> openingFailed());
    }

    private void openingFailed() {
        opening = false;
        if (map.isEmpty()) {
            view.showMessage("The map couldn't be downloaded. Check your internet connection - trying again in a "
                    + "minute.");
        }
    }

    private void use(StarMap newMap) {
        selected = selected < 0 ? -1 : newMap.indexOf(map.system(selected).id());
        pilots = Map.of();
        followed = null;
        map = newMap;
        shortcuts = Shortcuts.of(map, wormholes.open());
        plan();
        showLayer();
        showRoute();
        arrival = view.destination();
        history.clear();
        showWays();
        loadMyData();
        refreshLive();
        follower.ask();
        findWantedAgent();
    }

    void showAgent(long agentId) {
        wantedAgent = agentId;
        if (!map.isEmpty()) {
            findWantedAgent();
        }
    }

    private void findWantedAgent() {
        if (wantedAgent != null) {
            long agentId = wantedAgent;
            wantedAgent = null;
            BackgroundLoader.load(agentGeneration, () -> agentDao.find(agentId),
                    found -> found.ifPresent(this::showAgent), "where an agent is");
        }
    }

    private void showAgent(AgentRow agent) {
        StarMap.Station station = agent.stationId() == null ? null
                : map.station(agent.stationId()).orElse(null);
        if (station == null) {
            JOptionPane.showMessageDialog(this, agent.agentName() + " isn't on the map, because no stargate leads to "
                    + agent.solarSystemName() + ".", "Map", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        choose(new int[] {map.indexOf(station.systemId())});
        stations.open(station.id(), agent.agentId());
    }

    private Optional<List<AgentRow>> agentsAt(List<Long> stationIds) {
        agentImportService.importInBackgroundIfMissing();
        return agentDao.isEmpty() ? Optional.empty() : Optional.of(agentDao.atStations(stationIds));
    }

    private void refreshWhileOpen() {
        if (isWatched()) {
            if (map.isEmpty()) {
                openMap();
            } else {
                refreshLive();
            }
            loadFleet();
        }
    }

    private void refreshLive() {
        if (liveService.isDue()) {
            BackgroundLoader.load(liveGeneration, liveService::read, read -> {
                live = read;
                plan();
                showLayer();
                showStatus();
            }, "what happens in New Eden");
        }
        loadWormholes(() -> {
        });
        loadPilots();
    }

    private void loadWormholes(Runnable next) {
        if (wormholesCheck.isSelected() || !route.hubs().isEmpty()) {
            BackgroundLoader.load(wormholesGeneration, wormholeService::read, found -> {
                useWormholes(found);
                next.run();
            }, "the wormholes of Thera and Turnur");
        } else {
            wormholesGeneration.incrementAndGet();
            useWormholes(WormholeService.Found.NOTHING);
            next.run();
        }
    }

    private void useWormholes(WormholeService.Found found) {
        boolean changed = !found.open().equals(wormholes.open());
        wormholes = found;
        if (changed) {
            shortcuts = Shortcuts.of(map, wormholes.open());
            planRoute();
            showSystem();
        }
        showStatus();
    }

    private Shortcuts knownShortcuts() {
        return wormholesCheck.isSelected() ? shortcuts : route.shortcuts();
    }

    private void loadMyData() {
        BackgroundLoader.load(mineGeneration, mapService::myData, read -> {
            mine = read;
            showLayer();
        }, "your assets and kills for the map");
    }

    private void loadPilots() {
        if (!charactersCheck.isSelected() && !overlay.showsOthers()) {
            pilotsGeneration.incrementAndGet();
            located = List.of();
            showPilots();
            return;
        }
        BackgroundLoader.load(pilotsGeneration, locationService::locate, found -> {
            located = found;
            showPilots();
        }, "where your characters are");
    }

    private void followAnew() {
        followed = null;
        notFound = false;
        followingBegins = follower.followed() != null;
        showPilots();
    }

    private void followed(Located found) {
        Long before = followed == null ? null : followed.systemId();
        followed = found.systemId() == null && found.allowed() && before != null ? followed : found;
        notFound = found.systemId() == null && found.allowed();
        if (before != null && found.systemId() != null && !found.systemId().equals(before)) {
            goals.reached(found.character().characterId(), found.systemId());
        }
        showPilots();
        int system = found.systemId() == null ? -1 : map.indexOf(found.systemId());
        if (system < 0 || found.systemId().equals(before)) {
            return;
        }
        if (followingBegins) {
            followingBegins = false;
            choose(new int[] {system});
            return;
        }
        if (before != null && selected >= 0 && map.system(selected).id() == before) {
            selected = system;
            showSystem();
        }
        view.flyTo(new int[] {system});
        arrival = view.destination();
    }

    private List<Located> everyoneLocated() {
        List<Located> shown = charactersCheck.isSelected() ? located : List.of();
        return followed == null ? shown : Stream.concat(shown.stream().filter(found ->
                found.character().characterId() != followed.character().characterId()), Stream.of(followed)).toList();
    }

    private void showPilots() {
        Map<Integer, List<StarMapView.Pilot>> bySystem = new HashMap<>();
        List<Located> everyone = everyoneLocated();
        for (Located found : everyone) {
            int system = found.systemId() == null ? -1 : map.indexOf(found.systemId());
            if (system >= 0) {
                bySystem.computeIfAbsent(system, i -> new ArrayList<>()).add(new StarMapView.Pilot(
                        found.character().characterName(),
                        icons.liveImage(EveImage.portrait(found.character().characterId()),
                                StarMapView.PORTRAIT)));
            }
        }
        pilots = bySystem;
        notAllowed = everyone.stream().filter(found -> !found.allowed())
                .map(found -> found.character().characterName()).toList();
        view.showPilots(pilots);
        showSystem();
        showStatus();
        overlay.refresh();
    }

    private void showStatus() {
        if (map.isEmpty()) {
            return;
        }
        List<String> parts = new ArrayList<>();
        if (!live.missing().isEmpty()) {
            parts.add("Couldn't read " + String.join(", ", live.missing()) + " - trying again in a minute");
        } else if (live.countedAt() == null) {
            parts.add("Reading what happens in New Eden...");
        } else {
            parts.add("Kills and jumps of the hour until " + DateUtil.formatEveHour(live.countedAt()) + " EVE");
        }
        if (wormholes.failed()) {
            parts.add("Couldn't read the wormholes from EvE-Scout - trying again in a minute");
        }
        if (!notAllowed.isEmpty()) {
            parts.add("To see " + String.join(", ", notAllowed) + " here, log in again from File > Characters");
        }
        if (followed != null && notFound) {
            parts.add("Couldn't read where " + followed.character().characterName() + " is - trying again");
        } else if (followed != null && followed.systemId() != null && map.indexOf(followed.systemId()) < 0) {
            parts.add(followed.character().characterName() + " is in a system no stargate leads to, so it isn't on "
                    + "the map");
        }
        statusLabel.setText(String.join("  ·  ", parts));
    }

    private void showLayer() {
        if (map.isEmpty()) {
            return;
        }
        StarMapLook look = StarMapLook.of(layer(), map, live, mine, colors);
        view.show(look, map);
        layerCombo.setToolTipText(layer().description());
        layerLabel.setText(look.rankingTitle());
        ranking.show(look.ranking());
        showSystem();
        routePane.showSteps(map, route, live, colors);
        if (isJumpTabOpen()) {
            jumpPane.show(live, colors);
        }
        overlay.refresh();
    }

    private List<Fact> facts(int system) {
        return Stream.concat(StarMapFacts.of(map, system, live, mine, pilotsIn(system)).stream(),
                StarMapFacts.wormholes(map, system, knownShortcuts(), Instant.now()).stream()).toList();
    }

    private List<String> pilotsIn(int system) {
        return pilots.getOrDefault(system, List.of()).stream().map(StarMapView.Pilot::name).toList();
    }

    private List<Fact> factsUnderPointer(int system) {
        return Stream.concat(isJumpTabOpen() ? jumps.distances(system).stream() : Stream.empty(),
                facts(system).stream()).toList();
    }

    private StarMapCard cardOf(Way way) {
        return jumpPane.card(way);
    }

    private void choose(int[] systems) {
        go(() -> {
            if (systems.length == 1) {
                select(systems[0]);
            }
            view.flyTo(systems);
        });
    }

    private void go(Runnable move) {
        Place from = here();
        move.run();
        arrival = view.destination();
        history.moved(from, here());
        showWays();
    }

    private Place here() {
        StarMapCamera.Spot spot = view.destination();
        return new Place(selected, selected < 0 || view.shows(spot, selected) ? spot : arrival,
                tabs.getSelectedIndex());
    }

    private void goBack() {
        if (history.previous() != null) {
            goTo(history.back(here()));
        }
    }

    private void goForward() {
        if (history.next() != null) {
            goTo(history.forward(here()));
        }
    }

    private void goTo(Place place) {
        selected = place.system();
        showSystem();
        view.flyTo(place.spot());
        arrival = place.spot();
        tabs.setSelectedIndex(place.tab());
        showWays();
    }

    private void showWays() {
        showWay(backButton, "Back", history.previous(), "Alt+Left");
        showWay(forwardButton, "Forward", history.next(), "Alt+Right");
    }

    private void showWay(JButton button, String way, Place place, String keys) {
        button.setEnabled(place != null);
        button.setToolTipText(way + (place == null || place.system() < 0 ? ""
                : " to " + map.system(place.system()).name()) + " (" + keys + ")");
    }

    private void close() {
        if (selected >= 0) {
            history.closed(here());
            select(-1);
            showWays();
        }
    }

    private void select(int system) {
        selected = system;
        showSystem();
        if (system >= 0) {
            tabs.setSelectedComponent(systemPane);
        }
    }

    private void showSystem() {
        JumpRange range = selected < 0 ? JumpRange.OFF : systemPane.jumpRange();
        BitSet inRange = isJumpTabOpen() || range == JumpRange.OFF ? null
                : JumpPlanner.inRange(map, selected, range.lightYears());
        view.mark(selected, isJumpTabOpen() ? jumps.rings() : inRange);
        rangeButton.setVisible(inRange != null);
        if (inRange != null) {
            rangeButton.setText("Jump range: " + JumpText.range(range.lightYears()) + " from "
                    + map.system(selected).name());
            rangeButton.setToolTipText("The systems with a ring around them are in range of: " + range.ships()
                    + ". Click to turn it off.");
        }
        systemPane.show(map, selected, colors, selected < 0 ? List.of() : facts(selected),
                selected >= 0 && route.avoided().contains(map.system(selected).id()),
                inRange == null ? 0 : inRange.cardinality(), knownShortcuts());
        if (selected < 0) {
            stations.show("", List.of(), Map.of());
        } else {
            StarSystem shown = map.system(selected);
            stations.show(shown.name(), map.stationsIn(shown.id()), mine.stationAssets());
        }
    }

    private void plan() {
        route.plan(map, wormholes.open());
        jumps.surroundings(map, Set.copyOf(avoided()), live.incursions().stream()
                .flatMap(incursion -> incursion.systemIds().stream()).map(map::indexOf).filter(i -> i >= 0)
                .collect(Collectors.toSet()));
    }

    private void planRoute() {
        plan();
        showRoute();
    }

    private List<Integer> avoided() {
        return route.avoided().stream().map(map::indexOf).filter(i -> i >= 0).toList();
    }

    private void showRoute() {
        List<Integer> avoided = avoided();
        boolean jumpsShown = jumping && (isJumpTabOpen() || !jumps.way().isEmpty());
        Way way = jumpsShown ? jumps.way() : Way.NONE;
        view.showRoute(jumpsShown ? way.gates() : route.systems(), way.stops(),
                jumpsShown ? jumps.places() : List.of(), Set.copyOf(avoided));
        view.showShortcuts(wormholesCheck.isSelected() ? shortcuts : Shortcuts.NONE);
        view.offer(isJumpTabOpen() ? jumps.others() : List.of());
        routePane.show(map, route, live, colors);
        jumpPane.show(live, colors);
        avoidedPane.show(map, avoided, colors);
        avoidButton.setText(avoided.isEmpty() ? "Avoid" : "Avoid (" + avoided.size() + ")");
        overlay.refresh();
    }

    private void newRoute(Runnable change) {
        go(() -> changeRoute(change));
    }

    private void changeRoute(Runnable change) {
        change.run();
        goals.planned(route.to() == null ? null : route.to().id());
        planRoute();
        flyToRoute();
        tabs.setSelectedComponent(routePane);
    }

    private void flyToRoute() {
        if (!route.systems().isEmpty()) {
            view.flyTo(route.systems().stream().mapToInt(Integer::intValue).toArray());
            arrival = view.destination();
        }
    }

    private void newJumps(Runnable change) {
        go(() -> {
            changeJumps(change);
            flyToJumps();
        });
    }

    private void changeJumps(Runnable change) {
        int[] before = jumps.focus();
        change.run();
        if (isJumpTabOpen()) {
            showRoute();
            showSystem();
        } else {
            tabs.setSelectedComponent(jumpPane);
        }
        if (!Arrays.equals(before, jumps.focus())) {
            flyToJumps();
        }
    }

    private void flyToJumps() {
        int[] focus = jumps.focus();
        if (focus.length > 0) {
            view.flyTo(focus);
            arrival = view.destination();
        }
    }

    private void toggleAvoided(int system) {
        long id = map.system(system).id();
        if (route.avoided().contains(id)) {
            route.stopAvoiding(id);
        } else {
            route.avoid(id);
        }
        avoidedChanged();
    }

    private void avoidedChanged() {
        saveIds(SettingsDao.STAR_MAP_AVOIDED, route.avoided());
        planRoute();
        showSystem();
    }

    private void sent(long character, List<Long> places, boolean clearOthers) {
        goals.sent(character, places.stream().map(place -> map.station(place).map(StarMap.Station::systemId)
                .orElse(place)).toList(), clearOthers);
        overlay.refresh();
    }

    private void open(String url) {
        try {
            Browser.open(url);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Couldn't open the browser:\n" + url, "Map",
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    private void openZkillboard(int system) {
        StarSystem shown = map.system(system);
        open(ZkillboardLink.system(shown.name(), shown.id()).url());
    }

    private void openDotlan(int system) {
        open("https://evemaps.dotlan.net/system/" + map.system(system).name().replace(' ', '_'));
    }

    private final class OverlaySurroundings implements StarMapOverlay.Surroundings {

        @Override
        public StarMap map() {
            return map;
        }

        @Override
        public StarMapLayer layer() {
            return StarMapPanel.this.layer();
        }

        @Override
        public Live live() {
            return live;
        }

        @Override
        public MyData mine() {
            return mine;
        }

        @Override
        public Set<Integer> avoided() {
            return Set.copyOf(StarMapPanel.this.avoided());
        }

        @Override
        public List<Integer> way(int from) {
            List<Integer> way = new ArrayList<>(List.of(from));
            for (long goal : goals.of(follower.followed().characterId())) {
                List<Integer> leg = RoutePlanner.route(map, map.system(way.getLast()).id(), goal,
                        route.preference(), route.avoided(), route.shortcuts());
                way.addAll(leg.subList(Math.min(1, leg.size()), leg.size()));
            }
            return way.size() > 1 ? way : List.of();
        }

        @Override
        public Shortcuts shortcuts() {
            return route.shortcuts();
        }

        @Override
        public void forgetWay() {
            goals.forget();
            overlay.refresh();
        }

        @Override
        public int example() {
            return selected >= 0 ? selected : map.indexOf(JITA);
        }

        @Override
        public EveCharacter followed() {
            return follower.followed();
        }

        @Override
        public Located place() {
            return followed;
        }

        @Override
        public boolean notFound() {
            return notFound;
        }

        @Override
        public List<Located> everyone() {
            return located;
        }

        @Override
        public void followSomebody() {
            follower.followSomebody();
        }

        @Override
        public void needed() {
            onShown();
        }

        @Override
        public void warn(String text) {
            JOptionPane.showMessageDialog(StarMapPanel.this, text, "Map", JOptionPane.WARNING_MESSAGE);
        }
    }

    private final class ViewActions implements StarMapView.Listener {

        @Override
        public void selected(int system) {
            if (system < 0) {
                close();
            } else if (!isJumpTabOpen() || !jumpPane.clicked(system)) {
                choose(new int[] {system});
            }
        }

        @Override
        public void wayTaken(Way way) {
            jumpPane.take(way);
        }

        @Override
        public void wholeMapWanted() {
            go(() -> view.flyTo(StarMapCamera.Spot.WHOLE_MAP));
        }

        @Override
        public void backWanted() {
            goBack();
        }

        @Override
        public void forwardWanted() {
            goForward();
        }

        @Override
        public void menuWanted(int system, int x, int y) {
            menu(system).show(view, x, y);
        }
    }

    JPopupMenu menu(int system) {
        JPopupMenu menu = new JPopupMenu();
        StarSystem clicked = map.system(system);
        boolean avoided = route.avoided().contains(clicked.id());
        JMenuItem title = new JMenuItem(clicked.name());
        title.setEnabled(false);
        menu.add(title);
        menu.addSeparator();
        menu.add(autopilot.destinationItem(clicked.id(), clicked.name()));
        menu.add(autopilot.waypointItem(clicked.id(), clicked.name()));
        menu.addSeparator();
        item(menu, "Route From Here", () -> newRoute(() -> route.leaveFrom(clicked)));
        item(menu, "Route To Here", () -> newRoute(() -> route.goTo(clicked)));
        item(menu, avoided ? "Stop Avoiding on Routes" : "Avoid on Routes", () -> toggleAvoided(system));
        menu.addSeparator();
        item(menu, "Jump From Here", () -> newJumps(() -> jumps.travel(clicked, jumps.to())));
        item(menu, "Jump To Here", () -> newJumps(() -> jumps.travel(jumps.from(), clicked)));
        item(menu, "Jump Through Here", () -> newJumps(() -> jumps.goThrough(clicked)))
                .setEnabled(jumps.canGoThrough(clicked));
        menu.addSeparator();
        item(menu, "Copy Name", () -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(clicked.name()), null));
        item(menu, "Open on zKillboard", () -> openZkillboard(system));
        item(menu, "Open on Dotlan", () -> openDotlan(system));
        return menu;
    }

    private static JMenuItem item(JPopupMenu menu, String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        return menu.add(item);
    }

    private final class SystemActions implements StarMapSystemPane.Actions {

        @Override
        public void setDestination(JComponent button, int system) {
            autopilot.setDestination(button, map.system(system).id(), map.system(system).name());
        }

        @Override
        public void addWaypoint(JComponent button, int system) {
            autopilot.addWaypoint(button, map.system(system).id(), map.system(system).name());
        }

        @Override
        public void routeFrom(int system) {
            newRoute(() -> route.leaveFrom(map.system(system)));
        }

        @Override
        public void routeTo(int system) {
            newRoute(() -> route.goTo(map.system(system)));
        }

        @Override
        public void jumpFrom(int system) {
            newJumps(() -> jumps.travel(map.system(system), jumps.to()));
        }

        @Override
        public void jumpTo(int system) {
            newJumps(() -> jumps.travel(jumps.from(), map.system(system)));
        }

        @Override
        public void avoid(int system) {
            toggleAvoided(system);
        }

        @Override
        public void zkillboard(int system) {
            openZkillboard(system);
        }

        @Override
        public void dotlan(int system) {
            openDotlan(system);
        }

        @Override
        public void choose(int[] systems) {
            StarMapPanel.this.choose(systems);
        }

        @Override
        public void jumpRangeChanged() {
            showSystem();
        }
    }

    private final class AvoidActions implements StarMapAvoidedPane.Actions {

        @Override
        public List<StarMap.Place> suggest(String text) {
            return map.suggestSystems(text, SUGGESTIONS);
        }

        @Override
        public boolean avoid(String name) {
            Optional<StarSystem> found = map.find(name);
            found.ifPresent(system -> {
                route.avoid(system.id());
                avoidedChanged();
            });
            return found.isPresent();
        }

        @Override
        public void stopAvoiding(int[] systems) {
            for (int system : systems) {
                route.stopAvoiding(map.system(system).id());
            }
            avoidedChanged();
        }

        @Override
        public void stopAvoidingAll() {
            route.stopAvoidingAll();
            avoidedChanged();
        }

        @Override
        public void choose(int[] systems) {
            avoidMenu.close();
            StarMapPanel.this.choose(systems);
        }
    }

    private final class JumpActions implements StarMapJumpPane.Actions {

        @Override
        public List<StarMap.Place> suggest(String text) {
            return map.suggestSystems(text, SUGGESTIONS);
        }

        @Override
        public Optional<StarSystem> find(String name) {
            return map.find(name);
        }

        @Override
        public void travel(Runnable change) {
            newJumps(change);
        }

        @Override
        public void change(Runnable change) {
            changeJumps(change);
        }

        @Override
        public void arrived(Runnable change) {
            boolean waited = jumps.focus().length == 0;
            change.run();
            showRoute();
            showSystem();
            if (waited && isJumpTabOpen()) {
                flyToJumps();
            }
        }

        @Override
        public void avoid(int system) {
            toggleAvoided(system);
        }

        @Override
        public void choose(int system) {
            StarMapPanel.this.choose(new int[] {system});
        }

        @Override
        public void point(Way way) {
            view.point(way);
        }
    }

    private final class RouteActions implements StarMapRoutePane.Actions {

        @Override
        public List<StarMap.Place> suggest(String text) {
            return map.suggestSystems(text, SUGGESTIONS);
        }

        @Override
        public boolean isSystem(String name) {
            return map.find(name).isPresent();
        }

        @Override
        public void routeTyped(String from, String to) {
            StarSystem start = map.find(from).orElse(null);
            StarSystem end = map.find(to).orElse(null);
            if (!Objects.equals(start, route.from()) || !Objects.equals(end, route.to())) {
                newRoute(() -> {
                    route.leaveFrom(start);
                    route.goTo(end);
                });
            }
        }

        @Override
        public void preferred(Preference preference) {
            settingsDao.set(SettingsDao.STAR_MAP_ROUTE, preference.name());
            changeRoute(() -> route.prefer(preference));
        }

        @Override
        public void use(long hub, boolean used) {
            List<Integer> before = route.systems();
            route.use(hub, used);
            saveIds(SettingsDao.STAR_MAP_ROUTE_HUBS, route.hubs());
            planRoute();
            showSystem();
            loadWormholes(() -> {
                if (!before.equals(route.systems()) && tabs.getSelectedComponent() == routePane) {
                    flyToRoute();
                }
            });
        }

        @Override
        public void swap() {
            changeRoute(route::swap);
        }

        @Override
        public void clear() {
            changeRoute(route::clear);
        }

        @Override
        public void setInGame(JComponent button) {
            autopilot.setRoute(button, route.systems().stream().map(map::system).toList());
        }

        @Override
        public void stopAvoidingAll() {
            route.stopAvoidingAll();
            avoidedChanged();
        }

        @Override
        public void choose(int[] systems) {
            StarMapPanel.this.choose(systems);
        }
    }
}
