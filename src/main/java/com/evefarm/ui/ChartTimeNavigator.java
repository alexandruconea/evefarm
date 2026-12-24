package com.evefarm.ui;

import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.XYPlot;
import org.jfree.data.Range;
import org.jfree.data.xy.XYDataset;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Cursor;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Rectangle2D;

final class ChartTimeNavigator extends MouseAdapter {

    private static final double ZOOM_STEP = 1.2;
    private static final double MIN_SPAN_MILLIS = 30 * 60 * 1000;
    private static final int FRAME_MILLIS = 8;
    private static final double GLIDE_MILLIS = 55;
    private static final double ARRIVED = 0.0003;
    private static final int CLICK_SLACK = 4;

    private final ChartView chartView;
    private final Runnable onNavigate;
    private final Timer glide = new Timer(FRAME_MILLIS, e -> glide());
    private Range wantedTime;
    private Range wantedValues;
    private long lastFrame;
    private int pressedX = -1;
    private boolean pressedTwice;
    private Range rangeAtPress;

    ChartTimeNavigator(ChartView chartView, Runnable onNavigate) {
        this.chartView = chartView;
        this.onNavigate = onNavigate;
    }

    void install() {
        chartView.addMouseListener(this);
        chartView.addMouseMotionListener(this);
        chartView.addMouseWheelListener(this);
    }

    static Range zoom(Range current, double anchor, double factor) {
        return new Range(anchor - (anchor - current.getLowerBound()) * factor,
                anchor + (current.getUpperBound() - anchor) * factor);
    }

    static Range valuesAround(XYDataset dataset, Range window) {
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        for (int series = 0; series < dataset.getSeriesCount(); series++) {
            int before = -1;
            int after = -1;
            for (int item = 0; item < dataset.getItemCount(series); item++) {
                double x = dataset.getXValue(series, item);
                double y = dataset.getYValue(series, item);
                if (x < window.getLowerBound()) {
                    before = item;
                } else if (x > window.getUpperBound()) {
                    after = after < 0 ? item : after;
                } else if (!Double.isNaN(y)) {
                    lowest = Math.min(lowest, y);
                    highest = Math.max(highest, y);
                }
            }
            for (int neighbour : new int[]{before, after}) {
                double y = neighbour < 0 ? Double.NaN : dataset.getYValue(series, neighbour);
                if (!Double.isNaN(y)) {
                    lowest = Math.min(lowest, y);
                    highest = Math.max(highest, y);
                }
            }
        }
        if (lowest > highest) {
            return null;
        }
        double margin = highest > lowest ? (highest - lowest) * 0.05 : Math.max(1, Math.abs(highest) * 0.05);
        double lower = lowest >= 0 ? Math.max(0, lowest - margin) : lowest - margin;
        return new Range(lower, highest + margin);
    }

    static Range keepInside(Range range, Range full) {
        if (range.getLength() >= full.getLength()) {
            return full;
        }
        double lower = Math.max(full.getLowerBound(),
                Math.min(range.getLowerBound(), full.getUpperBound() - range.getLength()));
        return new Range(lower, lower + range.getLength());
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        Rectangle2D area = chartView.getScreenDataArea();
        Range full = fullRange();
        if (full == null || !area.contains(e.getPoint())) {
            return;
        }
        Range shown = time().getRange();
        double length = (isGliding() ? wantedTime : shown).getLength()
                * Math.pow(ZOOM_STEP, e.getPreciseWheelRotation());
        if (length >= MIN_SPAN_MILLIS) {
            double anchor = time().java2DToValue(e.getX(), area, plot().getDomainAxisEdge());
            glideTo(keepInside(zoom(shown, anchor, length / shown.getLength()), full));
        }
    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e) && chartView.getScreenDataArea().contains(e.getPoint())) {
            pressedX = e.getX();
            pressedTwice = e.getClickCount() == 2;
            rangeAtPress = time().getRange();
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        Range full = fullRange();
        if (pressedX < 0 || time().isAutoRange() || full == null) {
            return;
        }
        chartView.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        double shift = (e.getX() - pressedX) / chartView.getScreenDataArea().getWidth() * rangeAtPress.getLength();
        Range dragged = keepInside(Range.shift(rangeAtPress, -shift), full);
        time().setRange(dragged);
        glideTo(dragged);
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (pressedX < 0) {
            return;
        }
        Range full = fullRange();
        boolean stayed = Math.abs(e.getX() - pressedX) < CLICK_SLACK;
        pressedX = -1;
        chartView.setCursor(null);
        if (pressedTwice && stayed && full != null) {
            glideTo(full);
        }
    }

    boolean isGliding() {
        return glide.isRunning();
    }

    void showAll() {
        glide.stop();
        time().setAutoRange(true);
        values().setAutoRange(true);
    }

    void fitValues() {
        if (time().isAutoRange()) {
            showAll();
        } else {
            glideTo(isGliding() ? wantedTime : time().getRange());
        }
    }

    private void glideTo(Range range) {
        Range around = valuesAround(plot().getDataset(), range);
        wantedTime = range;
        wantedValues = around == null ? values().getRange() : around;
        if (!isGliding()) {
            lastFrame = System.nanoTime();
            glide.start();
        }
        onNavigate.run();
    }

    private void glide() {
        Toolkit.getDefaultToolkit().sync();
        long now = System.nanoTime();
        step((now - lastFrame) / 1e6);
        lastFrame = now;
    }

    void step(double millis) {
        double share = 1 - Math.exp(-millis / GLIDE_MILLIS);
        boolean arrived = approach(time(), wantedTime, share) & approach(values(), wantedValues, share);
        if (arrived && wantedTime.equals(fullRange())) {
            showAll();
        } else if (arrived) {
            glide.stop();
        }
    }

    private static boolean approach(ValueAxis axis, Range wanted, double share) {
        double lower = wanted.getLowerBound() - axis.getLowerBound();
        double upper = wanted.getUpperBound() - axis.getUpperBound();
        if ((Math.abs(lower) + Math.abs(upper)) * (1 - share) < wanted.getLength() * ARRIVED) {
            axis.setRange(wanted);
            return true;
        }
        axis.setRange(new Range(axis.getLowerBound() + lower * share, axis.getUpperBound() + upper * share));
        return false;
    }

    private XYPlot plot() {
        return chartView.getChart().getXYPlot();
    }

    private ValueAxis time() {
        return plot().getDomainAxis();
    }

    private ValueAxis values() {
        return plot().getRangeAxis();
    }

    private Range fullRange() {
        Range data = plot().getDataRange(time());
        if (data == null || data.getLength() <= 0) {
            return null;
        }
        return Range.expand(data, time().getLowerMargin(), time().getUpperMargin());
    }
}
