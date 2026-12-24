package com.evefarm.ui;

import com.formdev.flatlaf.FlatLaf;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.ui.RectangleInsets;

import javax.swing.UIManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Stroke;
import java.awt.font.FontRenderContext;
import java.text.DateFormatSymbols;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

record ChartStyle(boolean dark, Color background, Color gridline, Color secondaryInk, Color mutedInk,
                  Color baseline, Font uiFont, Font axisFont) {

    static final Stroke GRIDLINE_STROKE = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
            0f, new float[]{2f, 2f}, 0f);

    static ChartStyle current(String backgroundKey) {
        boolean dark = FlatLaf.isLafDark();
        Color background = UiColors.themed(backgroundKey, dark ? new Color(43, 43, 43) : Color.WHITE);
        Font uiFont = UIManager.getFont("Label.font");
        if (uiFont == null) {
            uiFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        return new ChartStyle(dark, background,
                dark ? UiColors.blend(Color.WHITE, background, 0.14) : new Color(0xe1, 0xe0, 0xd9),
                dark ? new Color(0xc3, 0xc2, 0xb7) : new Color(0x52, 0x51, 0x4e),
                new Color(0x89, 0x87, 0x81),
                dark ? UiColors.blend(Color.WHITE, background, 0.24) : new Color(0xc3, 0xc2, 0xb7),
                uiFont, uiFont.deriveFont(Font.PLAIN, uiFont.getSize2D() - 1f));
    }

    void apply(JFreeChart chart, XYPlot plot) {
        chart.setBackgroundPaint(null);
        chart.setAntiAlias(true);
        chart.setTextAntiAlias(true);
        plot.setBackgroundPaint(null);
        plot.setOutlineVisible(false);
        plot.setInsets(new RectangleInsets(4, 8, 4, halfOfTheLongestDate()));
        plot.setDomainGridlinePaint(gridline);
        plot.setRangeGridlinePaint(gridline);
        plot.setDomainGridlineStroke(GRIDLINE_STROKE);
        plot.setRangeGridlineStroke(GRIDLINE_STROKE);
        for (ValueAxis axis : List.of(plot.getDomainAxis(), plot.getRangeAxis())) {
            axis.setTickLabelFont(axisFont);
            axis.setTickLabelPaint(secondaryInk);
            axis.setLabelFont(axisFont);
            axis.setLabelPaint(mutedInk);
            axis.setTickMarksVisible(false);
        }
        plot.getDomainAxis().setAxisLinePaint(baseline);
        plot.getRangeAxis().setAxisLineVisible(false);
    }

    private double halfOfTheLongestDate() {
        FontRenderContext smooth = new FontRenderContext(null, true, true);
        double longest = Arrays.stream(DateFormatSymbols.getInstance(Locale.US).getShortMonths())
                .mapToDouble(month -> axisFont.getStringBounds("30-" + month + ", 00:00", smooth).getWidth())
                .max().orElse(0);
        return Math.ceil(longest / 2) + 1;
    }
}
