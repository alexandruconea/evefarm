package com.evefarm.ui;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.JFreeChart;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

final class ChartView extends ChartPanel {

    private BufferedImage picture;

    ChartView(JFreeChart chart, Dimension size) {
        super(chart, size.width, size.height, 0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE, true, false, false,
                false, false, false, true);
        setMouseZoomable(false);
    }

    @Override
    protected BufferedImage paintChartToBuffer(Graphics2D g2, Dimension bufferSize, Dimension chartSize,
                                               Point2D anchor, ChartRenderingInfo info) {
        if (picture == null || picture.getWidth() != bufferSize.width || picture.getHeight() != bufferSize.height) {
            picture = new BufferedImage(bufferSize.width, bufferSize.height, BufferedImage.TYPE_INT_RGB);
            setRefreshBuffer(true);
        }
        if (getRefreshBuffer()) {
            setRefreshBuffer(false);
            Graphics2D g = picture.createGraphics();
            g.setRenderingHint(PictureBands.PICTURE, picture);
            PictureBands.paint(g, band -> {
                band.setColor(getBackground());
                band.fillRect(0, 0, bufferSize.width, bufferSize.height);
            });
            g.scale(bufferSize.getWidth() / chartSize.getWidth(), bufferSize.getHeight() / chartSize.getHeight());
            getChart().draw(g, new Rectangle(chartSize), anchor, info);
            g.dispose();
        }
        return picture;
    }
}
