package com.evefarm.ui;

import com.formdev.flatlaf.FlatLaf;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.axis.ValueTick;
import org.jfree.chart.plot.CrosshairState;
import org.jfree.chart.plot.PlotRenderingInfo;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.RendererUtils;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.general.DatasetUtils;
import org.jfree.data.time.TimeSeriesCollection;
import org.jfree.data.xy.XYDataset;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

final class TrackerPlot extends XYPlot {

    private static final String TOTAL = "Total";
    private static final Stroke TOTAL_STROKE = new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Stroke SOLID_STROKE = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final Stroke DASHED_STROKE = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
            0f, new float[]{7f, 5f}, 0f);
    private static final Stroke DOT_STROKE = new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final int FADE_ALPHA = 70;

    private record Line(Color color, Stroke stroke, Path2D path) {
    }

    TrackerPlot(ValueAxis time, ValueAxis values) {
        super(new TimeSeriesCollection(), time, values, new XYLineAndShapeRenderer(true, false));
    }

    static Stroke strokeFor(String seriesName) {
        if (TOTAL.equals(seriesName)) {
            return TOTAL_STROKE;
        }
        return TrackerChartFactory.isDashed(seriesName) ? DASHED_STROKE : SOLID_STROKE;
    }

    @Override
    protected void drawDomainGridlines(Graphics2D g2, Rectangle2D dataArea, List<ValueTick> ticks) {
        PictureBands.paint(g2, g -> super.drawDomainGridlines(g, dataArea, ticks));
    }

    @Override
    protected void drawRangeGridlines(Graphics2D g2, Rectangle2D dataArea, List<ValueTick> ticks) {
        PictureBands.paint(g2, g -> super.drawRangeGridlines(g, dataArea, ticks));
    }

    @Override
    public boolean render(Graphics2D g2, Rectangle2D dataArea, int index, PlotRenderingInfo info,
                          CrosshairState crosshairState) {
        XYDataset dataset = getDataset(index);
        if (DatasetUtils.isEmptyOrNull(dataset)) {
            return false;
        }
        boolean dark = FlatLaf.isLafDark();
        List<Line> lines = new ArrayList<>();
        Path2D area = new Path2D.Double();
        for (int series = 0; series < dataset.getSeriesCount(); series++) {
            String name = String.valueOf(dataset.getSeriesKey(series));
            Path2D path = path(dataset, series, dataArea);
            lines.add(new Line(TrackerChartFactory.colorFor(name, dark),
                    dataset.getItemCount(series) == 1 ? DOT_STROKE : strokeFor(name), path));
            if (TOTAL.equals(name)) {
                area = areaUnder(path, Math.min(dataArea.getMaxY(),
                        getRangeAxis().valueToJava2D(0, dataArea, getRangeAxisEdge())));
            }
        }
        Path2D filled = area;
        Color total = TrackerChartFactory.colorFor(TOTAL, dark);
        GradientPaint fade = new GradientPaint(
                0, (float) dataArea.getMinY(), UiColors.withAlpha(total, FADE_ALPHA),
                0, (float) dataArea.getMaxY(), UiColors.withAlpha(total, 0));
        PictureBands.paint(g2, g -> {
            g.setPaint(fade);
            g.fill(filled);
            for (Line line : lines.reversed()) {
                g.setPaint(line.color());
                g.setStroke(line.stroke());
                g.draw(line.path());
            }
        });
        return true;
    }

    private Path2D path(XYDataset dataset, int series, Rectangle2D dataArea) {
        ValueAxis time = getDomainAxis();
        int[] visible = RendererUtils.findLiveItems(dataset, series, time.getLowerBound(), time.getUpperBound());
        int first = Math.max(visible[0] - 1, 0);
        int last = Math.min(visible[1] + 1, dataset.getItemCount(series) - 1);
        Path2D path = new Path2D.Double();
        for (int item = first; item <= last; item++) {
            double x = time.valueToJava2D(dataset.getXValue(series, item), dataArea, getDomainAxisEdge());
            double y = getRangeAxis().valueToJava2D(dataset.getYValue(series, item), dataArea, getRangeAxisEdge());
            if (item == first) {
                path.moveTo(x, y);
            }
            path.lineTo(x, y);
        }
        return path;
    }

    private static Path2D areaUnder(Path2D line, double bottom) {
        Rectangle2D bounds = line.getBounds2D();
        Path2D area = new Path2D.Double(line);
        area.lineTo(bounds.getMaxX(), bottom);
        area.lineTo(bounds.getMinX(), bottom);
        return area;
    }
}
