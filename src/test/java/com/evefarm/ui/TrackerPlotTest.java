package com.evefarm.ui;

import com.evefarm.model.TrackerSnapshot;
import com.formdev.flatlaf.FlatLaf;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.event.ChartProgressEvent;
import org.jfree.data.Range;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackerPlotTest {

    private static final Instant START = Instant.parse("2026-12-01T12:00:00Z");
    private static final Color TOTAL = TrackerChartFactory.colorFor("Total", FlatLaf.isLafDark());
    private static final Color WALLET = TrackerChartFactory.colorFor("Wallet Balance", FlatLaf.isLafDark());

    private final TrackerPlot plot = new TrackerPlot(new DateAxis(), new IskAxis());
    private final ChartView view = new ChartView(new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, plot, false),
            new Dimension(700, 500));

    private void show(double... wallets) {
        List<TrackerSnapshot> snapshots = new ArrayList<>();
        for (int day = 0; day < wallets.length; day++) {
            snapshots.add(TrackerSnapshot.of(1, START.plus(Duration.ofDays(day)), wallets[day], 60, 0, 0, 0, 0, 0, 0, 0,
                    0, 0, 0));
        }
        plot.setDataset(new TrackerChartFactory().buildDataset(snapshots, Set.of("Total", "Wallet Balance", "Assets")));
        plot.getRangeAxis().setRange(0, 200);
    }

    private BufferedImage painted(int width, int height) {
        ChartStyle.current("Panel.background").apply(view.getChart(), plot);
        plot.setDomainGridlinesVisible(false);
        plot.setRangeGridlinesVisible(false);
        view.setBackground(Color.WHITE);
        view.setSize(width, height);
        BufferedImage screen = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = screen.createGraphics();
        view.paint(g);
        g.dispose();
        return screen;
    }

    private Color at(BufferedImage screen, double days, double value) {
        return at(screen, days, value, 0);
    }

    private Color at(BufferedImage screen, double days, double value, int below) {
        Rectangle2D area = view.getScreenDataArea();
        double x = plot.getDomainAxis().valueToJava2D(START.toEpochMilli() + days * 86_400_000, area,
                plot.getDomainAxisEdge());
        double y = plot.getRangeAxis().valueToJava2D(value, area, plot.getRangeAxisEdge());
        return new Color(screen.getRGB((int) x, (int) y + below));
    }

    // A thin line can fall between two pixels, which are then a bit paler than the line.
    private void assertLine(Color expected, BufferedImage screen, double days, double value) {
        List<Color> across = IntStream.rangeClosed(-1, 1).mapToObj(below -> at(screen, days, value, below)).toList();
        assertTrue(across.stream().anyMatch(color -> Math.abs(color.getRed() - expected.getRed()) <= 60
                && Math.abs(color.getGreen() - expected.getGreen()) <= 60
                && Math.abs(color.getBlue() - expected.getBlue()) <= 60), () -> expected + " is not in " + across);
    }

    @Test
    void theChartIsDrawnAtTheSizeOfAFullScreenWindow() {
        show(100, 120);
        painted(3600, 2098);

        assertEquals(1, view.getScaleX());
        assertEquals(1, view.getScaleY());
        assertEquals(new Rectangle2D.Double(0, 0, 3600, 2098),
                new Rectangle2D.Double(0, 0, view.getChartRenderingInfo().getChartArea().getWidth(),
                        view.getChartRenderingInfo().getChartArea().getHeight()));
    }

    @Test
    void drawingTheChartDoesNotAskForItToBeDrawnAgain() {
        show(100, 120, 90);
        List<Integer> drawings = new ArrayList<>();
        view.getChart().addProgressListener(event -> {
            if (event.getType() == ChartProgressEvent.DRAWING_FINISHED) {
                drawings.add(event.getPercent());
            }
        });

        painted(700, 500);
        assertFalse(view.getRefreshBuffer(), "or the page would draw itself forever");
        drawings.clear();
        view.paint(new BufferedImage(700, 500, BufferedImage.TYPE_INT_RGB).createGraphics());
        assertEquals(0, drawings.size(), "nothing changed, so the same picture is shown");
        plot.getDomainAxis().setRange(new Range(START.toEpochMilli(), START.toEpochMilli() + 1000));
        view.paint(new BufferedImage(700, 500, BufferedImage.TYPE_INT_RGB).createGraphics());
        assertEquals(1, drawings.size());
    }

    @ParameterizedTest
    @ValueSource(ints = {700, 701, 702, 703, 704})
    void everySeriesHasItsColorAndOnlyTheTotalIsFilled(int height) {
        show(100, 100, 100);
        BufferedImage screen = painted(900, height);

        assertLine(TOTAL, screen, 0.5, 160);
        assertLine(WALLET, screen, 0.5, 100);
        assertEquals(Color.WHITE, at(screen, 0.5, 190));
        assertNotEquals(Color.WHITE, at(screen, 0.5, 130));
    }

    @ParameterizedTest
    @ValueSource(ints = {700, 701, 702, 703, 704})
    void theLinesReachTheEdgesWhenNoSnapshotIsInSight(int height) {
        show(100, 100, 100);
        plot.getDomainAxis().setRange(START.toEpochMilli() + 86_400_000 * 1.2, START.toEpochMilli() + 86_400_000 * 1.6);
        BufferedImage screen = painted(900, height);

        assertLine(WALLET, screen, 1.21, 100);
        assertLine(WALLET, screen, 1.59, 100);
        assertNotEquals(Color.WHITE, at(screen, 1.21, 130));
    }

    @Test
    void theOnlySnapshotIsADot() {
        show(100);
        BufferedImage screen = painted(900, 700);

        assertEquals(WALLET, at(screen, 0, 100));
        assertEquals(TOTAL, at(screen, 0, 160));
        assertEquals(Color.WHITE, at(screen, 0, 130));
    }

    @Test
    void aTrackerWithoutSnapshotsIsAnEmptyChart() {
        show();
        BufferedImage screen = painted(900, 700);

        assertEquals(Color.WHITE.getRGB(), screen.getRGB(450, 300));
    }
}
