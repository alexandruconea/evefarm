package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.IndustryJobRow;
import com.evefarm.service.BuildRankingService;
import com.evefarm.service.CorporationService;
import com.evefarm.tray.LinuxTray;
import com.evefarm.update.ReleaseInfo;
import com.evefarm.update.UpdateInstaller;
import com.evefarm.util.AppInfo;
import com.evefarm.util.AppPaths;
import com.evefarm.util.Browser;
import com.evefarm.util.Platform;
import com.evefarm.util.Text;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;

import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.AWTException;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Stream;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MainFrame extends JFrame {

    private static final Logger LOG = Logger.getLogger(MainFrame.class.getName());

    private record TabGroup(String key, String label, Icon icon, TabPanel panel, List<SubTabs.Page> pages) {

        boolean hasSubTabs() {
            return pages.size() > 1;
        }

        List<String> pageKeys() {
            return pages.stream().map(SubTabs.Page::key).toList();
        }
    }

    private enum UpdateCheck { MENU, STARTUP, DAILY }

    private static final int FIRST_UPDATE_CHECK_DELAY_MILLIS = 3_000;
    private static final int UPDATE_CHECK_INTERVAL_MILLIS = 24 * 60 * 60 * 1000;
    private static final int NOTIFICATION_TRAY_MILLIS = 20_000;
    private static final String STANDINGS_GROUP = "group.standings";
    private static final String STANDINGS_PAGE = "standings";
    private static final String AGENTS_PAGE = "agents";
    private static final String INDUSTRY_GROUP = "group.industry";
    private static final String CALCULATOR_PAGE = "industry";
    private static final String MAP_PAGE = "map";

    private final AppContext appContext;
    private final Map<String, TabGroup> tabGroups = new LinkedHashMap<>();
    private ReleaseInfo availableRelease;
    private final UpdateNotice updateNotice = new UpdateNotice(() -> showUpdateDialog(availableRelease));
    private TrayIcon trayIcon;
    private LinuxTray linuxTray;
    private MarketOrdersPanel marketOrdersPanel;
    private StandingsPanel standingsPanel;
    private AgentsPanel agentsPanel;
    private StarMapPanel starMapPanel;
    private IndustryPanel industryPanel;
    private final MainTabs mainTabs = new MainTabs(TabPanel::onShown, this::showTabMenu);
    private DataUpdater dataUpdater;
    private BackupRestoreFlow backupRestoreFlow;

    public MainFrame(AppContext appContext) {
        initComponents();
        this.appContext = appContext;
        postInit();
    }

    private void postInit() {
        setTitle(AppInfo.NAME + " " + AppInfo.version());
        setIconImages(AppIcon.ofWindows());
        setupTrayIcon();
        fileMenu.setIcon(FontAwesome.bar("folder"));
        updateMenu.setIcon(FontAwesome.bar("arrows-rotate"));
        optionsMenu.setIcon(FontAwesome.bar("gear"));
        charactersItem.setIcon(FontAwesome.menu("user"));
        updateItem.setIcon(FontAwesome.menu("arrows-rotate"));
        settingsItem.setIcon(FontAwesome.menu("gear"));
        showTabsItem.setIcon(FontAwesome.menu("eye"));
        backupItem.setIcon(FontAwesome.menu("box-archive"));
        restoreItem.setIcon(FontAwesome.menu("folder-open"));
        exitItem.setIcon(FontAwesome.menu("door-open"));
        backupRestoreFlow = new BackupRestoreFlow(this, appContext, enabled -> {
            backupItem.setEnabled(enabled);
            restoreItem.setEnabled(enabled);
        }, this::exitApplication);

        marketOrdersPanel = new MarketOrdersPanel(appContext);
        group("group.values", "Values", "chart-column",
                page("values", "Values", "chart-pie", new ValuesPanel(appContext)),
                page("tracker", "Tracker", "chart-line", new TrackerPanel(appContext)),
                page("forecast", "Forecast", "arrow-trend-up", new ForecastPage(appContext)),
                page("assets", "Assets", FontAwesome.menu("box", "assets"), new AssetsPanel(appContext)));
        group("group.wallet", "Wallet", "wallet",
                page("journal", "Journal", "book", new DataTablePanel<>(appContext, "journal",
                        new JournalTableModel(), "entries",
                        "Nothing in the journal yet.\nRun Update > Journal to read it from EVE.", () -> Stream.concat(
                                appContext.journalService.getJournalRows().stream(),
                                appContext.corporationService.journalRows().stream()).toList())),
                page("transactions", "Transactions", "right-left", new DataTablePanel<>(appContext,
                        "transactions", new TransactionsTableModel(), "transactions",
                        "No transactions yet.\nRun Update > Transactions to read them from EVE.", () -> Stream.concat(
                                appContext.transactionService.getTransactionRows().stream(),
                                appContext.corporationService.transactionRows().stream()).toList())),
                page("marketOrders", "Market Orders", "tag", marketOrdersPanel),
                page("contracts", "Contracts", "handshake", new ContractsPanel(appContext)));
        standingsPanel = new StandingsPanel(appContext, this::showOnMap);
        tab("lpStore", "LP Store", FontAwesome.bar("star", "lp-store"),
                new LpStoreTabs(appContext, this::showStandings));
        tab("kills", "NPC Kills", "crosshairs", new NpcKillsPanel(appContext));
        tab("abyss", "Abyss", "hurricane", new AbyssPanel(appContext, this::showTrayNotification));
        starMapPanel = new StarMapPanel(appContext, this::showInAgents);
        tab(MAP_PAGE, "Map", "map", starMapPanel);
        industryPanel = new IndustryPanel(appContext);
        group(INDUSTRY_GROUP, "Industry", "industry",
                page(CALCULATOR_PAGE, "Calculator", "calculator", industryPanel),
                page("whatToBuild", "What to Build", FontAwesome.menu("arrow-trend-up", "what-to-build"),
                        new WhatToBuildPanel(appContext, industryPanel::rankingSettings, this::showInCalculator)),
                page("industryJobs", "Jobs", "hammer", new DataTablePanel<>(appContext, "industryJobs",
                        new IndustryJobsTableModel(), "jobs",
                        "No industry jobs yet.\nRun Update > Industry Jobs to read them from EVE.",
                        () -> CorporationService.merged(
                                appContext.industryJobService.getJobRows(null),
                                appContext.corporationService.jobRows(), IndustryJobRow::jobId))),
                page("blueprints", "Blueprints", FontAwesome.menu("file-lines", "blueprints"), new DataTablePanel<>(
                        appContext, "blueprints", new BlueprintsTableModel(), "blueprints",
                        "No blueprints yet.\nRun Update > Blueprints to read them from EVE.", () -> Stream.concat(
                                appContext.blueprintService.getBlueprintRows().stream(),
                                appContext.corporationService.blueprintRows().stream()).toList())),
                page("mining", "Mining", "gem", new MiningPanel(appContext)));
        agentsPanel = new AgentsPanel(appContext, this::showOnMap);
        group(STANDINGS_GROUP, "Standings", "scale-balanced",
                page(STANDINGS_PAGE, "Standings", "ranking-star", standingsPanel),
                page(AGENTS_PAGE, "Agents", "id-badge", agentsPanel));
        tab("skills", "Skills", "brain", new SkillsPanel(appContext));

        rebuildTabs();
        SwingUtilities.invokeLater(starMapPanel::startOverlay);
        dataUpdater = new DataUpdater(appContext);
        dataUpdater.addFinishedListener(result -> {
            onDataUpdated();
            showUpdateFailures(result);
        });
        restoreWindowState();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                saveWindowState();
                appContext.voiceService.close();
                removeTrayIcon();
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
                if (isVisible()) {
                    removeLinuxTray();
                }
            }

            @Override
            public void windowIconified(WindowEvent e) {
                if (hasOpenDialog()) {
                    return;
                }
                if (Platform.isLinux()) {
                    minimizeToLinuxTray();
                }
                if (trayIcon == null) {
                    return;
                }
                try {
                    SystemTray.getSystemTray().add(trayIcon);
                    setVisible(false);
                } catch (AWTException ex) {
                    LOG.log(Level.WARNING, "Failed to add tray icon - minimizing normally instead", ex);
                }
            }
        });

        if (appContext.characterService.listCharacters().isEmpty()) {
            SwingUtilities.invokeLater(this::showCharacters);
        }

        setupUpdates();
        UiSounds.apply("true".equals(appContext.settingsDao.getOrDefault(SettingsDao.UI_SOUNDS, "false")),
                appContext.settingsDao.getInt(SettingsDao.UI_SOUND_VOLUME, UiSounds.DEFAULT_VOLUME));
        setupBeltKillAlerts();
        appContext.notificationService.addListener(notification -> SwingUtilities.invokeLater(
                () -> showTrayNotification(notification.caption(), notification.text())));
        appContext.marketWatchService.addListener(() -> SwingUtilities.invokeLater(() -> {
            if (marketOrdersPanel.isShowing()) {
                marketOrdersPanel.onShown();
            }
        }));
        appContext.schedulerService.addSnapshotListener(() -> SwingUtilities.invokeLater(() -> {
            dataUpdater.reloadCooldowns();
            onDataUpdated();
        }));
    }

    private void setupBeltKillAlerts() {
        Runnable check = () -> {
            try {
                appContext.beltKillMilestoneService.checkForNewMilestone().ifPresent(milestone ->
                        SwingUtilities.invokeLater(() -> showTrayNotification("Belt hunting milestone",
                                String.format(Locale.US, "Your characters have killed %,d NPCs in asteroid belts.",
                                        milestone))));
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to check the belt kill milestone", e);
            }
        };
        appContext.killService.addLogChangeListener(check);
        Thread baseline = new Thread(check, "belt-kill-milestone");
        baseline.setDaemon(true);
        baseline.start();
    }

    private void showTrayNotification(String caption, String text) {
        if (Platform.isLinux() && LinuxNotifications.send(caption, text)) {
            return;
        }
        if (trayIcon == null) {
            LOG.info(caption + ": " + text);
            return;
        }
        SystemTray tray = SystemTray.getSystemTray();
        boolean addedHere = !List.of(tray.getTrayIcons()).contains(trayIcon);
        try {
            if (addedHere) {
                tray.add(trayIcon);
            }
            trayIcon.displayMessage(caption, text, TrayIcon.MessageType.INFO);
        } catch (AWTException e) {
            LOG.log(Level.WARNING, "Could not show the notification: " + text, e);
            return;
        }
        if (addedHere) {
            Timer removal = new Timer(NOTIFICATION_TRAY_MILLIS, e -> {
                if (isVisible()) {
                    tray.remove(trayIcon);
                }
            });
            removal.setRepeats(false);
            removal.start();
        }
    }

    private void setupUpdates() {
        JMenu helpMenu = new JMenu("Help");
        helpMenu.setIcon(FontAwesome.bar("circle-question"));
        JMenuItem checkItem = new JMenuItem("Check for Updates...", FontAwesome.menu("arrows-rotate"));
        checkItem.addActionListener(e -> checkForUpdates(UpdateCheck.MENU));
        JMenuItem aboutItem = new JMenuItem("About " + AppInfo.NAME, FontAwesome.menu("file-lines"));
        aboutItem.addActionListener(e -> showAbout());
        helpMenu.add(checkItem);
        helpMenu.add(aboutItem);
        jMenuBar1.remove(updateMenu);
        jMenuBar1.remove(optionsMenu);
        jMenuBar1.add(new BarGap());
        jMenuBar1.add(mainTabs.strip());
        jMenuBar1.add(new BarGap());
        jMenuBar1.add(updateMenu);
        jMenuBar1.add(optionsMenu);
        jMenuBar1.add(helpMenu);
        jMenuBar1.add(Box.createHorizontalGlue());
        jMenuBar1.add(updateNotice);
        jMenuBar1.add(new UpdateButton(dataUpdater));
        jMenuBar1.setLayout(new TopBarLayout(jMenuBar1, mainTabs, updateNotice));
        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_TITLE, false);
        getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICON, false);
        if (!(UIManager.getLookAndFeel() instanceof FlatLaf)) {
            WindowChrome.install(this, jMenuBar1);
        }

        announceIfJustUpdated();
        Thread cleanup = new Thread(UpdateInstaller::cleanUpAfterUpdate, "update-cleanup");
        cleanup.setDaemon(true);
        cleanup.start();

        if (!AppInfo.isDevBuild()) {
            Timer startup = new Timer(FIRST_UPDATE_CHECK_DELAY_MILLIS, e -> checkForUpdates(UpdateCheck.STARTUP));
            startup.setRepeats(false);
            startup.start();
            Timer daily = new Timer(UPDATE_CHECK_INTERVAL_MILLIS, e -> checkForUpdates(UpdateCheck.DAILY));
            daily.start();
        }
    }

    private void announceIfJustUpdated() {
        String current = AppInfo.version();
        String previous = appContext.settingsDao.get(SettingsDao.LAST_RUN_VERSION).orElse(null);
        appContext.settingsDao.set(SettingsDao.LAST_RUN_VERSION, current);
        if (previous != null && !AppInfo.isDevBuild() && AppInfo.compareVersions(current, previous) > 0) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, updated(previous, current),
                    "Updated", JOptionPane.INFORMATION_MESSAGE));
        }
        UpdateInstaller.takeUpdateFailure().ifPresent(reason -> SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(this,
                        "The last update couldn't be installed, so " + AppInfo.NAME + " is still on version "
                                + current + ".\n\nReason: " + reason
                                + "\n\nYou can try again from Help > Check for Updates. Details are in\n"
                                + AppPaths.appDataDir().resolve("logs").resolve("updater.log"),
                        "Update Failed", JOptionPane.WARNING_MESSAGE)));
    }

    static String updated(String previous, String current) {
        String updated = AppInfo.NAME + " was updated from " + previous + " to " + current + ".";
        return AppInfo.compareVersions(previous, AppInfo.LAST_VERSION_WITH_FORMER_NAME) > 0 ? updated
                : updated + "\n\n" + AppInfo.FORMER_NAME + " is now called " + AppInfo.NAME
                + ". Your characters and all your data are here, as you left them.";
    }

    private void checkForUpdates(UpdateCheck check) {
        boolean userAsked = check == UpdateCheck.MENU;
        if (!userAsked && !appContext.updateService.isAutoCheckEnabled()) {
            return;
        }
        new SwingWorker<Optional<ReleaseInfo>, Void>() {
            @Override
            protected Optional<ReleaseInfo> doInBackground() throws Exception {
                return appContext.updateService.findNewerRelease(AppInfo.version());
            }

            @Override
            protected void done() {
                Optional<ReleaseInfo> release;
                try {
                    release = get();
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    LOG.log(Level.INFO, "Update check failed", cause);
                    if (userAsked) {
                        JOptionPane.showMessageDialog(MainFrame.this,
                                "Couldn't check for updates:\n" + cause.getMessage(),
                                "Check for Updates", JOptionPane.WARNING_MESSAGE);
                    }
                    return;
                }
                if (release.isEmpty()) {
                    if (userAsked) {
                        JOptionPane.showMessageDialog(MainFrame.this,
                                "You have the latest version (" + AppInfo.version() + ").",
                                "Check for Updates", JOptionPane.INFORMATION_MESSAGE);
                    }
                    return;
                }
                if (!userAsked && appContext.updateService.isSkipped(release.get())) {
                    return;
                }
                availableRelease = release.get();
                updateNotice.announce(availableRelease.version());
                if (userAsked || (check == UpdateCheck.STARTUP && isVisible())) {
                    showUpdateDialog(availableRelease);
                } else if (!isVisible() || (getExtendedState() & JFrame.ICONIFIED) != 0) {
                    showTrayNotification(AppInfo.NAME + " " + availableRelease.version() + " is available",
                            "Open " + AppInfo.NAME + " to update.");
                }
            }
        }.execute();
    }

    private void showUpdateDialog(ReleaseInfo release) {
        new AppUpdateDialog(this, appContext, release, this::exitApplication).setVisible(true);
        if (appContext.updateService.isSkipped(release)) {
            updateNotice.setVisible(false);
        }
    }

    private void showAbout() {
        Object[] options = {"GitHub Page", "Close"};
        int choice = JOptionPane.showOptionDialog(this,
                AppInfo.NAME + " " + AppInfo.version() + "\n\n"
                        + "Your data: " + AppPaths.appDataDir() + "\n"
                        + "Backups: " + AppPaths.backupDir() + "\n"
                        + "Logs: " + AppPaths.appDataDir().resolve("logs"),
                "About " + AppInfo.NAME, JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                options, options[1]);
        if (choice == 0) {
            try {
                Browser.open(AppInfo.HOME_PAGE);
            } catch (Exception e) {
                LOG.log(Level.INFO, "Couldn't open the GitHub page", e);
            }
        }
    }

    private void setupTrayIcon() {
        if (Platform.isLinux() || !SystemTray.isSupported()) {
            return;
        }
        PopupMenu popup = new PopupMenu();
        MenuItem openItem = new MenuItem("Open");
        openItem.addActionListener(e -> restoreFromTray());
        MenuItem exit = new MenuItem("Exit");
        exit.addActionListener(e -> exitApplication());
        popup.add(openItem);
        popup.addSeparator();
        popup.add(exit);

        int size = (int) Math.round(SystemTray.getSystemTray().getTrayIconSize().width
                * getGraphicsConfiguration().getDefaultTransform().getScaleX());
        trayIcon = new TrayIcon(AppIcon.ofTray(size), AppInfo.NAME + " " + AppInfo.version(), popup);
        trayIcon.setImageAutoSize(true);
        trayIcon.addActionListener(e -> restoreFromTray());
    }

    private boolean hasOpenDialog() {
        return Arrays.stream(getOwnedWindows()).anyMatch(window -> window instanceof Dialog && window.isVisible());
    }

    private void minimizeToLinuxTray() {
        removeLinuxTray();
        linuxTray = LinuxTray.show(AppInfo.NAME, AppInfo.NAME + " " + AppInfo.version(), AppIcon.ofLinuxTray(),
                (tray, event) -> SwingUtilities.invokeLater(() -> onLinuxTray(tray, event)));
    }

    private void onLinuxTray(LinuxTray tray, LinuxTray.Event event) {
        if (tray != linuxTray) {
            return;
        }
        switch (event) {
            case SHOWN -> setVisible(false);
            case LOST -> setVisible(true);
            case OPEN -> restoreFromTray();
            case EXIT -> exitApplication();
        }
    }

    private void removeLinuxTray() {
        if (linuxTray != null) {
            linuxTray.close();
            linuxTray = null;
        }
    }

    private void removeTrayIcon() {
        removeLinuxTray();
        if (trayIcon != null) {
            SystemTray.getSystemTray().remove(trayIcon);
        }
    }

    public void bringToFront() {
        restoreFromTray();
    }

    private void restoreFromTray() {
        removeTrayIcon();
        setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
        setVisible(true);
        toFront();
        requestFocus();
    }

    private void restoreWindowState() {
        Integer width = parseIntSetting(SettingsDao.WINDOW_WIDTH);
        Integer height = parseIntSetting(SettingsDao.WINDOW_HEIGHT);
        boolean maximized = "true".equals(appContext.settingsDao.getOrDefault(SettingsDao.WINDOW_MAXIMIZED, "false"));

        if (width != null && height != null) {
            setSize(new Dimension(width, height));
        }
        setLocationRelativeTo(null);
        if (maximized) {
            setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
    }

    private Integer parseIntSetting(String key) {
        try {
            return appContext.settingsDao.get(key).map(Integer::parseInt).orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void saveWindowState() {
        boolean maximized = (getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
        appContext.settingsDao.set(SettingsDao.WINDOW_MAXIMIZED, String.valueOf(maximized));
        if (!maximized) {
            appContext.settingsDao.set(SettingsDao.WINDOW_WIDTH, String.valueOf(getWidth()));
            appContext.settingsDao.set(SettingsDao.WINDOW_HEIGHT, String.valueOf(getHeight()));
        }
    }

    private void rebuildTabs() {
        Set<String> hidden = TabVisibility.readHidden(appContext.settingsDao);
        List<MainTabs.Tab> shown = new ArrayList<>();
        for (TabGroup group : orderedGroups()) {
            boolean visible = group.hasSubTabs() && group.panel() instanceof SubTabs subTabs
                    ? subTabs.showPages(hidden) : !hidden.contains(group.key());
            if (visible) {
                shown.add(new MainTabs.Tab(group.label(), group.icon(), group.panel()));
            }
        }
        mainTabs.setTabs(shown);
        if (hidden.contains(MAP_PAGE)) {
            starMapPanel.closeOverlay();
        }
    }

    private void showTabMenu(TabPanel panel, MouseEvent e) {
        tabGroups.values().stream().filter(group -> group.panel() == panel).findFirst()
                .ifPresent(group -> showTabMenu(e, group.pageKeys()));
    }

    private void showTabMenu(MouseEvent e, List<String> pageKeys) {
        Set<String> hidden = TabVisibility.readHidden(appContext.settingsDao);
        boolean othersShown = tabGroups.values().stream().flatMap(group -> group.pageKeys().stream())
                .anyMatch(key -> !hidden.contains(key) && !pageKeys.contains(key));
        JPopupMenu menu = new JPopupMenu();
        JMenuItem close = new JMenuItem("Close Tab", FontAwesome.menu("xmark"));
        close.setEnabled(othersShown);
        close.addActionListener(event -> closeTab(pageKeys));
        JMenuItem showTabs = new JMenuItem("Show Tabs...", FontAwesome.menu("eye"));
        showTabs.addActionListener(event -> showTabVisibility());
        menu.add(close);
        menu.addSeparator();
        menu.add(showTabs);
        menu.show(e.getComponent(), e.getX(), e.getY());
    }

    private void showStandings(StandingTarget target) {
        open(STANDINGS_GROUP, STANDINGS_PAGE);
        standingsPanel.reveal(target);
    }

    private void showInCalculator(BuildRankingService.Ranked ranked) {
        open(INDUSTRY_GROUP, CALCULATOR_PAGE);
        industryPanel.open(ranked.choice().blueprintId(), ranked.source() == BuildRankingService.Source.INVENTED,
                ranked.me(), ranked.te());
    }

    private void showInAgents(long agentId) {
        open(STANDINGS_GROUP, AGENTS_PAGE);
        agentsPanel.reveal(agentId);
    }

    private void showOnMap(long agentId) {
        open(MAP_PAGE, MAP_PAGE);
        starMapPanel.showAgent(agentId);
    }

    private void open(String groupKey, String pageKey) {
        Set<String> hidden = TabVisibility.readHidden(appContext.settingsDao);
        if (hidden.remove(pageKey)) {
            TabVisibility.writeHidden(appContext.settingsDao, hidden);
            rebuildTabs();
        }
        TabPanel panel = tabGroups.get(groupKey).panel();
        mainTabs.select(panel);
        if (panel instanceof SubTabs subTabs) {
            subTabs.pages().stream()
                    .filter(page -> page.key().equals(pageKey))
                    .findFirst()
                    .ifPresent(subTabs::select);
        }
    }

    private void closeTab(List<String> pageKeys) {
        Set<String> hidden = TabVisibility.readHidden(appContext.settingsDao);
        hidden.addAll(pageKeys);
        TabVisibility.writeHidden(appContext.settingsDao, hidden);
        rebuildTabs();
    }

    private void group(String key, String label, String icon, SubTabs.Page... pages) {
        tabGroups.put(key, new TabGroup(key, label, FontAwesome.bar(icon),
                new SubTabs(appContext.settingsDao, key, pages), List.of(pages)));
    }

    private void tab(String key, String label, String icon, TabPanel panel) {
        tab(key, label, FontAwesome.bar(icon), panel);
    }

    private void tab(String key, String label, Icon barIcon, TabPanel panel) {
        tabGroups.put(key, new TabGroup(key, label, barIcon, panel,
                List.of(new SubTabs.Page(key, label, barIcon, panel))));
    }

    private static SubTabs.Page page(String key, String title, String icon, TabPanel panel) {
        return page(key, title, FontAwesome.menu(icon), panel);
    }

    private static SubTabs.Page page(String key, String title, Icon icon, TabPanel panel) {
        return new SubTabs.Page(key, title, icon, panel);
    }

    private void onCharactersChanged() {
        tabGroups.values().forEach(group -> group.panel().refreshCharacterFilter());
    }

    private List<TabGroup> orderedGroups() {
        Map<String, List<String>> pageKeys = new LinkedHashMap<>();
        tabGroups.forEach((key, group) -> pageKeys.put(key, group.pageKeys()));
        return TabVisibility.orderGroups(TabVisibility.readOrder(appContext.settingsDao), pageKeys).stream()
                .map(tabGroups::get).toList();
    }

    private JMenuItem charactersItem;
    private JMenuItem exitItem;
    private JMenu fileMenu;
    private JMenuBar jMenuBar1;
    private JSeparator jSeparator1;
    private JMenu optionsMenu;
    private JMenuItem settingsItem;
    private JMenuItem showTabsItem;
    private JSeparator jSeparator2;
    private JMenuItem backupItem;
    private JMenuItem restoreItem;
    private JMenu updateMenu;
    private JMenuItem updateItem;

    private void initComponents() {

        jMenuBar1 = new JMenuBar();
        fileMenu = new JMenu();
        charactersItem = new JMenuItem();
        jSeparator1 = new JSeparator();
        exitItem = new JMenuItem();
        updateMenu = new JMenu();
        updateItem = new JMenuItem();
        optionsMenu = new JMenu();
        settingsItem = new JMenuItem();
        showTabsItem = new JMenuItem();
        jSeparator2 = new JSeparator();
        backupItem = new JMenuItem();
        restoreItem = new JMenuItem();

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setTitle(AppInfo.NAME);
        setMinimumSize(new Dimension(1000, 650));

        fileMenu.setText("File");

        charactersItem.setText("Characters...");
        charactersItem.addActionListener(e -> showCharacters());
        fileMenu.add(charactersItem);
        fileMenu.add(jSeparator1);

        exitItem.setText("Exit");
        exitItem.addActionListener(e -> exitApplication());
        fileMenu.add(exitItem);

        jMenuBar1.add(fileMenu);

        updateMenu.setText("Update");

        updateItem.setText("Update...");
        updateItem.addActionListener(e -> showDataUpdate());
        updateMenu.add(updateItem);

        jMenuBar1.add(updateMenu);

        optionsMenu.setText("Options");

        settingsItem.setText("Settings...");
        settingsItem.addActionListener(e -> showSettings());
        optionsMenu.add(settingsItem);

        showTabsItem.setText("Show Tabs...");
        showTabsItem.addActionListener(e -> showTabVisibility());
        optionsMenu.add(showTabsItem);
        optionsMenu.add(jSeparator2);

        backupItem.setText("Backup Data...");
        backupItem.addActionListener(e -> backupRestoreFlow.backup());
        optionsMenu.add(backupItem);

        restoreItem.setText("Restore Data...");
        restoreItem.addActionListener(e -> backupRestoreFlow.restore());
        optionsMenu.add(restoreItem);

        jMenuBar1.add(optionsMenu);

        setJMenuBar(jMenuBar1);

        mainTabs.content().setPreferredSize(new Dimension(1000, 650));
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(mainTabs.content(), BorderLayout.CENTER);
        getContentPane().add(LegalFooter.create(), BorderLayout.SOUTH);

        pack();
    }

    private void showCharacters() {
        CharactersDialog dialog = new CharactersDialog(this, appContext, this::onCharactersChanged);
        dialog.setVisible(true);
    }

    private void showSettings() {
        SettingsDialog dialog = new SettingsDialog(this, appContext.settingsDao);
        dialog.setVisible(true);
    }

    private void showTabVisibility() {
        List<TabVisibilityDialog.Group> groups = orderedGroups().stream()
                .map(group -> new TabVisibilityDialog.Group(group.key(), group.label(), group.pages().stream()
                        .map(page -> new TabVisibilityDialog.Page(page.key(), page.title())).toList()))
                .toList();
        TabVisibilityDialog dialog = new TabVisibilityDialog(this, appContext.settingsDao, groups, this::rebuildTabs);
        dialog.setVisible(true);
    }

    private void exitApplication() {
        dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING));
    }

    private void showDataUpdate() {
        new UpdateDialog(this, dataUpdater).setVisible(true);
    }

    private void showUpdateFailures(DataUpdater.Result result) {
        List<String> failures = result.failures();
        List<String> needLogin = result.needLogin();
        if (failures.isEmpty() && needLogin.isEmpty()) {
            return;
        }
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        if (!needLogin.isEmpty()) {
            panel.add(new JLabel("<html><b>Add " + Text.escapeHtml(String.join(", ", needLogin)) + " again.</b><br>"
                    + "Isolated Tech can't use their saved logins here: EVE no longer accepts them, or they come from "
                    + "a backup<br>restored without its backup password. Adding a character again keeps all its "
                    + "history.</html>"), BorderLayout.NORTH);
        }
        if (!failures.isEmpty()) {
            JTextArea text = new JTextArea(String.join("\n", failures));
            TextAreaStyler.scrollable(text);
            JScrollPane scroll = new JScrollPane(text);
            scroll.setPreferredSize(new Dimension(520, 180));
            JPanel failed = new JPanel(new BorderLayout(0, 8));
            failed.add(new JLabel("<html>These updates failed and weren't counted as done, so you can retry them "
                    + "right away.<br>Details are also in the log (" + AppPaths.appDataDir().resolve("logs")
                    + ").</html>"), BorderLayout.NORTH);
            failed.add(scroll, BorderLayout.CENTER);
            panel.add(failed, BorderLayout.CENTER);
        }
        String title = failures.isEmpty() ? "Add your characters again" : "Some updates failed";
        if (needLogin.isEmpty()) {
            JOptionPane.showMessageDialog(this, panel, title, JOptionPane.WARNING_MESSAGE);
            return;
        }
        Object[] options = {"Add Characters...", "Close"};
        int choice = JOptionPane.showOptionDialog(this, panel, title, JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            showCharacters();
        }
    }

    private void onDataUpdated() {
        TabPanel selected = mainTabs.selected();
        tabGroups.values().forEach(group -> group.panel().onDataUpdated(group.panel() == selected));
    }
}
