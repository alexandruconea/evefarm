package com.evefarm.ui;

import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.ui.RectangleEdge;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

final class IskAxis extends NumberAxis {

    private static final int MOST_LABELS = 24;

    private double height;

    IskAxis() {
        setAutoRangeIncludesZero(false);
        setNumberFormatOverride(new CompactIskNumberFormat());
    }

    @Override
    protected void selectVerticalAutoTickUnit(Graphics2D g2, Rectangle2D dataArea, RectangleEdge edge) {
        height = dataArea.getHeight();
        super.selectVerticalAutoTickUnit(g2, dataArea, edge);
    }

    @Override
    protected double estimateMaximumTickLabelHeight(Graphics2D g2) {
        return Math.max(super.estimateMaximumTickLabelHeight(g2) * 2, height / MOST_LABELS);
    }
}
