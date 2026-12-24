package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.Corporation;
import com.evefarm.model.TrackerSnapshot;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.util.DateUtil;
import com.formdev.flatlaf.FlatLaf;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.LegendItem;
import org.jfree.chart.LegendItemCollection;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.entity.LegendItemEntity;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.time.TimeSeriesCollection;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class TrackerPanel extends TabPanel {

    private static final Logger LOG = Logger.getLogger(TrackerPanel.class.getName());
    private static final int POINT_PICK_RADIUS_PX = 8;
    private static final Color DELETE_MARKER_COLOR = new Color(0xE8, 0x11, 0x23);
    private static final Color HIDDEN_SERIES_COLOR = new Color(0x89, 0x87, 0x81, 120);
    private static final Ellipse2D LEGEND_DOT = new Ellipse2D.Double(-3.5, -3.5, 7, 7);
    private static final Line2D LEGEND_LINE = new Line2D.Double(-9, 0, 9, 0);
    private static final RectangleInsets AXIS_OFFSET = new RectangleInsets(4, 4, 4, 4);

    private final AppContext appContext;
    private final TrackerChartFactory chartFactory = new TrackerChartFactory();
    private final TrackerHoverOverlay hoverOverlay = new TrackerHoverOverlay();
    private final Map<String, JCheckBox> seriesCheckBoxes = new LinkedHashMap<>();
    private final AtomicInteger reloadGeneration = new AtomicInteger(0);
    private final CharacterSelection characters;
    private final DateRangeControls dates;
    private final JButton manageSnapshotsButton = new JButton("Manage Snapshots...", Icons.ARCHIVE);
    private final DefaultListModel<Corporation> corporationListModel = new DefaultListModel<>();
    private final JList<Corporation> corporationList;
    private JLabel corporationsTitle;
    private JScrollPane corporationsScroll;

    private ChartView chartPanel;
    private ChartTimeNavigator timeNavigator;
    private List<TrackerSnapshot> shownSnapshots = List.of();
    private boolean reloadingCorporations;

    public TrackerPanel(AppContext appContext) {
        super(new BorderLayout());
        this.appContext = appContext;
        characters = new CharacterSelection(appContext.characterService, appContext.itemIconService,
                this::reloadChart);
        dates = new DateRangeControls(this::reloadChart);
        corporationList = TileList.of(corporationListModel, corporation -> new TileList.Look(
                appContext.itemIconService.liveImage(EveImage.logo(corporation.corporationId()),
                        ItemIconService.RENDER_SIZE), corporation.label()));
        buildUi();
        dates.choose("1 Month");
        refreshCharacterFilter();
    }

    private void buildUi() {
        buildChart();
        JPanel card = new CardPanel(new BorderLayout());
        card.add(chartPanel, BorderLayout.CENTER);
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 0));
        center.add(card, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
        add(sidebar(), BorderLayout.EAST);
    }

    private JPanel sidebar() {
        JButton showButton = new JButton("Show", Icons.EYE);
        showButton.addActionListener(e -> reloadChart());
        JButton skillPointFiltersButton = new JButton("Skill Point Filters...", Icons.TARGET);
        skillPointFiltersButton.addActionListener(e ->
                new SkillPointFilterDialog(SwingUtilities.getWindowAncestor(this), appContext).setVisible(true));
        manageSnapshotsButton.addActionListener(e -> openSnapshotManager());

        for (String name : TrackerChartFactory.SERIES_NAMES) {
            JCheckBox checkBox = new JCheckBox(name, true);
            checkBox.addActionListener(e -> reloadChart());
            seriesCheckBoxes.put(name, checkBox);
        }
        CheckRows series = new CheckRows();
        series.show(seriesCheckBoxes.values());

        corporationList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        corporationList.setToolTipText("The corporations to add to the chart. A corporation has one snapshot a day "
                + "of its wallets, assets, market orders, industry jobs and contracts");
        corporationList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !reloadingCorporations) {
                reloadChart();
            }
        });

        Sidebar sidebar = new Sidebar();
        dates.addTo(sidebar);
        sidebar.row(showButton);
        sidebar.row(skillPointFiltersButton);
        sidebar.row(manageSnapshotsButton);
        sidebar.section("Series");
        sidebar.list(series, 1);
        characters.addTo(sidebar, 1);
        corporationsTitle = sidebar.section("Corporations");
        corporationsScroll = sidebar.list(corporationList, 0.5);
        return sidebar;
    }

    private void buildChart() {
        TrackerPlot plot = new TrackerPlot(
                new DateAxis("Scroll to zoom, drag to move, double-click to show everything",
                        TimeZone.getDefault(), Locale.US), new IskAxis());
        plot.setAxisOffset(AXIS_OFFSET);
        JFreeChart chart = new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, plot, true);

        ChartStyle style = ChartStyle.current("Table.background");
        style.apply(chart, plot);
        plot.setNoDataMessage("No snapshots in these days. Run Update > Tracker Snapshot to save one.");
        plot.setNoDataMessageFont(style.uiFont());
        plot.setNoDataMessagePaint(style.mutedInk());
        chart.getLegend().setBackgroundPaint(null);
        chart.getLegend().setItemPaint(UIManager.getColor("Label.foreground"));
        chart.getLegend().setItemFont(style.uiFont());

        chartPanel = new ChartView(chart, new Dimension(700, 500));
        chartPanel.setBackground(style.background());
        chartPanel.setDisplayToolTips(false);
        chartPanel.addOverlay(hoverOverlay);
        timeNavigator = new ChartTimeNavigator(chartPanel, hoverOverlay::clearHover);
        timeNavigator.install();
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    showPointMenu(e);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    showPointMenu(e);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverOverlay.clearHover();
            }
        };
        chartPanel.addMouseListener(pointer);
        chartPanel.addMouseMotionListener(pointer);
        Clicks.onLinks(chartPanel, this::seriesInLegendAt,
                series -> seriesCheckBoxes.get(series).isSelected() ? "Click to hide" : "Click to show",
                this::toggleSeries);
    }

    private String seriesInLegendAt(Point point) {
        return chartPanel.getEntityForPoint(point.x, point.y) instanceof LegendItemEntity legend
                && legend.getSeriesKey() instanceof String series && seriesCheckBoxes.containsKey(series) ? series : null;
    }

    @Override
    public void onShown() {
        reloadChart();
    }

    @Override
    public void refreshCharacterFilter() {
        characters.reload();
        reloadCorporations();
        reloadChart();
    }

    private void reloadCorporations() {
        List<Corporation> corporations;
        try {
            corporations = appContext.corporationTracker.corporations();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Failed to list the corporations for the Tracker", e);
            corporations = List.of();
        }
        reloadingCorporations = true;
        try {
            corporationListModel.clear();
            corporations.forEach(corporationListModel::addElement);
            if (!corporationListModel.isEmpty()) {
                corporationList.setSelectionInterval(0, corporationListModel.size() - 1);
            }
        } finally {
            reloadingCorporations = false;
        }
        boolean any = !corporations.isEmpty();
        corporationsTitle.setVisible(any);
        corporationsScroll.setVisible(any);
        revalidate();
    }

    private Set<Long> selectedCorporationIds() {
        return corporationList.getSelectedValuesList().stream()
                .map(Corporation::corporationId)
                .collect(Collectors.toSet());
    }

    private List<TrackerSnapshot> snapshots(Set<Long> characterIds, Set<Long> corporationIds, Instant from,
                                            Instant to) {
        List<TrackerSnapshot> snapshots = new ArrayList<>();
        if (!characterIds.isEmpty()) {
            snapshots.addAll(appContext.snapshotDao.listBetween(characterIds, from, to));
        }
        if (!corporationIds.isEmpty()) {
            snapshots.addAll(appContext.corporationTracker.snapshots(corporationIds, from, to));
        }
        snapshots.sort(Comparator.comparing(TrackerSnapshot::capturedAt));
        return snapshots;
    }

    static void delete(AppContext appContext, TrackerSnapshot snapshot) {
        if (snapshot.corporation()) {
            appContext.corporationTracker.delete(snapshot);
        } else {
            appContext.snapshotDao.delete(snapshot.characterId(), snapshot.capturedAt());
        }
    }

    private Set<String> visibleSeriesNames() {
        return seriesCheckBoxes.entrySet().stream()
                .filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    private void reloadChart() {
        if (chartPanel == null) {
            return;
        }
        Set<Long> characterIds = characters.selectedIds();
        Set<String> visibleSeries = visibleSeriesNames();
        Instant from = dates.from();
        Instant to = dates.to();
        Set<Long> corporationIds = selectedCorporationIds();
        BackgroundLoader.load(reloadGeneration, () -> snapshots(characterIds, corporationIds, from, to),
                snapshots -> applyDataset(snapshots, visibleSeries), "the tracker chart");
    }

    private void applyDataset(List<TrackerSnapshot> snapshots, Set<String> visibleSeries) {
        boolean newData = !snapshots.equals(shownSnapshots);
        shownSnapshots = snapshots;
        XYPlot plot = chartPanel.getChart().getXYPlot();
        hoverOverlay.clearHover();
        plot.setDataset(chartFactory.buildDataset(snapshots, visibleSeries));
        plot.setFixedLegendItems(legendItems(FlatLaf.isLafDark()));
        if (newData) {
            timeNavigator.showAll();
            if (!snapshots.isEmpty()) {
                hoverOverlay.startReveal();
            }
        } else {
            timeNavigator.fitValues();
        }
    }

    private LegendItemCollection legendItems(boolean dark) {
        Color labelColor = UIManager.getColor("Label.foreground");
        LegendItemCollection items = new LegendItemCollection();
        for (String name : TrackerChartFactory.SERIES_NAMES) {
            boolean shown = seriesCheckBoxes.get(name).isSelected();
            Color color = shown ? TrackerChartFactory.colorFor(name, dark) : HIDDEN_SERIES_COLOR;
            Stroke stroke = TrackerPlot.strokeFor(name);
            LegendItem item = new LegendItem(name, null, shown ? "Click to hide" : "Click to show", null,
                    true, LEGEND_DOT, true, color, false, color, stroke, true, LEGEND_LINE, stroke, color);
            item.setLabelPaint(shown ? labelColor : HIDDEN_SERIES_COLOR);
            item.setSeriesKey(name);
            items.add(item);
        }
        return items;
    }

    private void toggleSeries(String seriesName) {
        JCheckBox checkBox = seriesCheckBoxes.get(seriesName);
        checkBox.setSelected(!checkBox.isSelected());
        reloadChart();
    }

    private void updateHover(MouseEvent e) {
        XYPlot plot = chartPanel.getChart().getXYPlot();
        if (!(plot.getDataset() instanceof TimeSeriesCollection dataset) || dataset.getSeriesCount() == 0) {
            hoverOverlay.clearHover();
            return;
        }
        nearestItem(plot, dataset, e.getPoint(), Double.MAX_VALUE).ifPresentOrElse(
                item -> hoverOverlay.hover(item, e.getY()), hoverOverlay::clearHover);
    }

    private void showPointMenu(MouseEvent e) {
        XYPlot plot = chartPanel.getChart().getXYPlot();
        if (!(plot.getDataset() instanceof TimeSeriesCollection dataset) || dataset.getSeriesCount() == 0) {
            return;
        }
        OptionalInt item = nearestItem(plot, dataset, e.getPoint(), POINT_PICK_RADIUS_PX);
        if (item.isEmpty()) {
            return;
        }
        hoverOverlay.clearHover();
        Instant point = Instant.ofEpochMilli(dataset.getSeries(0).getTimePeriod(item.getAsInt()).getFirstMillisecond());
        List<TrackerSnapshot> snapshots = TrackerChartFactory.snapshotsAtPoint(shownSnapshots, point);
        if (snapshots.isEmpty()) {
            return;
        }

        ValueMarker marker = new ValueMarker(dataset.getXValue(0, item.getAsInt()), DELETE_MARKER_COLOR,
                new BasicStroke(1.5f));
        plot.addDomainMarker(marker);
        JPopupMenu menu = new JPopupMenu();
        JMenuItem deleteItem = new JMenuItem("Delete Snapshot (" + DateUtil.format(point) + ")", Icons.REMOVE);
        deleteItem.addActionListener(a -> deleteSnapshot(point, snapshots));
        menu.add(deleteItem);
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
                plot.removeDomainMarker(marker);
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {
            }
        });
        menu.show(chartPanel, e.getX(), e.getY());
    }

    private OptionalInt nearestItem(XYPlot plot, TimeSeriesCollection dataset, Point2D mouse, double maxDistance) {
        Rectangle2D dataArea = chartPanel.getScreenDataArea();
        if (!dataArea.contains(mouse)) {
            return OptionalInt.empty();
        }
        int nearest = -1;
        double nearestDistance = maxDistance;
        for (int i = 0; i < dataset.getItemCount(0); i++) {
            double x = plot.getDomainAxis().valueToJava2D(dataset.getXValue(0, i), dataArea,
                    plot.getDomainAxisEdge());
            double distance = Math.abs(x - mouse.getX());
            if (distance <= nearestDistance) {
                nearest = i;
                nearestDistance = distance;
            }
        }
        return nearest < 0 ? OptionalInt.empty() : OptionalInt.of(nearest);
    }

    private void deleteSnapshot(Instant point, List<TrackerSnapshot> snapshots) {
        long characters = snapshots.stream().map(TrackerSnapshot::characterId).distinct().count();
        String message = "Permanently delete the snapshot from " + DateUtil.format(point)
                + (characters > 1 ? " for all " + characters
                + (snapshots.stream().anyMatch(TrackerSnapshot::corporation) ? " characters and corporations"
                : " characters") : "")
                + "? Every value at this point is removed. This cannot be undone.";
        int result = JOptionPane.showConfirmDialog(this, message, "Delete Snapshot",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                for (TrackerSnapshot snapshot : snapshots) {
                    delete(appContext, snapshot);
                }
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Failed to delete the snapshot from " + point, e);
                    JOptionPane.showMessageDialog(TrackerPanel.this, "Couldn't delete the snapshot. Details are in the log.",
                            "Delete Snapshot", JOptionPane.ERROR_MESSAGE);
                }
                reloadChart();
            }
        }.execute();
    }

    private void openSnapshotManager() {
        Set<Long> characterIds = characters.selectedIds();
        Set<Long> corporationIds = selectedCorporationIds();
        Instant from = dates.from();
        Instant to = dates.to();

        manageSnapshotsButton.setEnabled(false);
        new SwingWorker<List<TrackerSnapshot>, Void>() {
            @Override
            protected List<TrackerSnapshot> doInBackground() {
                return snapshots(characterIds, corporationIds, from, to);
            }

            @Override
            protected void done() {
                manageSnapshotsButton.setEnabled(true);
                try {
                    new SnapshotManagerDialog(SwingUtilities.getWindowAncestor(TrackerPanel.this),
                            appContext, get(), TrackerPanel.this::reloadChart)
                            .setVisible(true);
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "Failed to load snapshots for Manage Snapshots", e);
                }
            }
        }.execute();
    }
}
