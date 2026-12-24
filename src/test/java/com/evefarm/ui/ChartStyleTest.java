package com.evefarm.ui;

import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.TickUnits;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.ui.RectangleInsets;
import org.jfree.data.time.TimeSeriesCollection;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartStyleTest {

    private static ChartStyle styleWith(Font font) {
        ChartStyle usual = ChartStyle.current("Table.background");
        return new ChartStyle(usual.dark(), usual.background(), usual.gridline(), usual.secondaryInk(),
                usual.mutedInk(), usual.baseline(), font, font);
    }

    private static double roomBesideTheLastDate(ChartStyle style, DateAxis dates) {
        XYPlot plot = new XYPlot(new TimeSeriesCollection(), dates, new IskAxis(), new XYLineAndShapeRenderer());
        plot.setAxisOffset(RectangleInsets.ZERO_INSETS);
        JFreeChart chart = new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, plot, false);
        style.apply(chart, plot);
        ChartRenderingInfo drawn = new ChartRenderingInfo();
        chart.createBufferedImage(700, 400, drawn);
        return 700 - drawn.getPlotInfo().getDataArea().getMaxX();
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 11, 12, 13, 14})
    void aDateAtTheVeryEndOfAChartIsShownWhole(int size) {
        for (String font : List.of(Font.DIALOG, Font.SERIF, Font.MONOSPACED)) {
            ChartStyle style = styleWith(new Font(font, Font.PLAIN, size));
            DateAxis dates = new DateAxis(null, TimeZone.getDefault(), Locale.US);
            double room = roomBesideTheLastDate(style, dates);

            TickUnits units = (TickUnits) dates.getStandardTickUnits();
            FontRenderContext smooth = new FontRenderContext(null, true, true);
            for (int month = 1; month <= 12; month++) {
                Instant evening = LocalDateTime.of(2026, month, 28, 20, 0).atZone(ZoneId.systemDefault()).toInstant();
                for (int unit = 0; unit < units.size(); unit++) {
                    String date = units.get(unit).valueToString(evening.toEpochMilli());
                    double half = style.axisFont().getStringBounds(date, smooth).getWidth() / 2;
                    assertTrue(half <= room, () -> date + " in " + font + " needs " + half + " and has " + room);
                }
            }
        }
    }
}
