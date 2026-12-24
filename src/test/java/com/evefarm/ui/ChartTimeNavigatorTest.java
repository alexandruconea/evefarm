package com.evefarm.ui;

import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.data.Range;
import org.jfree.data.xy.DefaultXYDataset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartTimeNavigatorTest {

    private static final long DAY = 86_400_000;
    private static final int SPIKE = 25;

    private final TrackerPlot plot = new TrackerPlot(new DateAxis(), new IskAxis());
    private final ChartView view = new ChartView(new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, plot, false),
            new Dimension(800, 500));
    private final ValueAxis time = plot.getDomainAxis();
    private final ValueAxis values = plot.getRangeAxis();
    private int navigated;
    private final ChartTimeNavigator navigator = new ChartTimeNavigator(view, () -> navigated++);

    @BeforeEach
    void aMonthOfSnapshotsWithOneSpike() {
        DefaultXYDataset dataset = new DefaultXYDataset();
        dataset.addSeries("Total", new double[][]{
                IntStream.rangeClosed(0, 30).mapToDouble(day -> day * DAY).toArray(),
                IntStream.rangeClosed(0, 30).mapToDouble(day -> day == SPIKE ? 1000 : 100).toArray()});
        plot.setDataset(dataset);
        view.setSize(800, 500);
        view.paint(new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB).createGraphics());
    }

    private int x(double share) {
        Rectangle2D area = view.getScreenDataArea();
        return (int) Math.round(area.getX() + area.getWidth() * share);
    }

    private double timeAt(int x) {
        return time.java2DToValue(x, view.getScreenDataArea(), plot.getDomainAxisEdge());
    }

    private void wheel(double share, int notches) {
        navigator.mouseWheelMoved(new MouseWheelEvent(view, MouseEvent.MOUSE_WHEEL, 0, 0, x(share), 200, 0, false,
                MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, notches));
    }

    private MouseEvent mouse(int id, int x, int clicks) {
        return new MouseEvent(view, id, 0, InputEvent.BUTTON1_DOWN_MASK, x, 200, clicks, false, MouseEvent.BUTTON1);
    }

    private void click(int pressedAt, int releasedAt, int clicks) {
        navigator.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, pressedAt, clicks));
        navigator.mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, releasedAt, 0));
    }

    private void arrive() {
        for (int frame = 0; frame < 200 && navigator.isGliding(); frame++) {
            navigator.step(8);
        }
        assertFalse(navigator.isGliding());
    }

    @Test
    void theWheelGlidesToTheZoomedTimeAndKeepsTheMomentUnderTheMouse() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            double days = time.getRange().getLength() / DAY;
            double pointed = timeAt(x(0.3));

            wheel(0.3, -3);
            assertEquals(days, time.getRange().getLength() / DAY, 1e-6, "nothing jumps");
            assertEquals(1, navigated);
            navigator.step(20);
            double onTheWay = time.getRange().getLength() / DAY;
            assertTrue(onTheWay < days && onTheWay > days / 1.728, "after a frame it shows " + onTheWay + " days");
            assertEquals(pointed, timeAt(x(0.3)), DAY / 1000.0);
            arrive();

            assertEquals(days / 1.728, time.getRange().getLength() / DAY, 1e-6);
            assertEquals(pointed, timeAt(x(0.3)), DAY / 1000.0);
        });
    }

    @Test
    void notchesTurnedWhileItStillGlidesAddUp() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            double days = time.getRange().getLength() / DAY;

            wheel(0.5, -1);
            navigator.step(8);
            wheel(0.5, -1);
            navigator.step(8);
            wheel(0.5, -1);
            arrive();

            assertEquals(days / 1.728, time.getRange().getLength() / DAY, 1e-6);
        });
    }

    @Test
    void theValuesFollowWhatIsInSight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            wheel(0, -8);
            arrive();
            assertEquals(105, values.getUpperBound(), 1e-6, "the spike is out of sight");

            wheel(0, 20);
            arrive();
            assertTrue(values.getUpperBound() > 1000);
            assertTrue(time.isAutoRange() && values.isAutoRange(), "everything is shown again");
        });
    }

    @Test
    void draggingMovesTheTimeWithTheMouseAndTheValuesSmoothly() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            wheel(0.55, -8);
            arrive();
            double top = values.getUpperBound();
            double pointed = timeAt(x(0.9));

            navigator.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, x(0.9), 1));
            navigator.mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, x(0.9) - 640, 1));
            navigator.mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, x(0.9) - 650, 1));
            assertTrue(new Range(time.getLowerBound(), time.getUpperBound()).contains(SPIKE * DAY));
            assertEquals(pointed, timeAt(x(0.9) - 650), DAY / 1000.0);
            assertEquals(top, values.getUpperBound(), "the values are still on their way");
            navigator.step(16);
            assertTrue(values.getUpperBound() > top && values.getUpperBound() < 1000);
            arrive();

            assertTrue(values.getUpperBound() > 1000);
            assertEquals(pointed, timeAt(x(0.9) - 650), DAY / 1000.0);
        });
    }

    @Test
    void draggingDoesNothingWhileEverythingIsShown() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            navigator.mousePressed(mouse(MouseEvent.MOUSE_PRESSED, x(0.5), 1));
            navigator.mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, x(0.8), 1));

            assertTrue(time.isAutoRange());
            assertEquals(0, navigated);
        });
    }

    @Test
    void aDoubleClickShowsEverythingAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Range all = time.getRange();
            wheel(0.7, -5);
            arrive();

            click(x(0.5), x(0.5), 1);
            click(x(0.5), x(0.5) + 40, 2);
            assertFalse(navigator.isGliding());
            click(x(0.5), x(0.5) + 2, 2);
            arrive();

            assertTrue(time.isAutoRange());
            assertEquals(all.getLength(), time.getRange().getLength(), 1);
        });
    }

    @Test
    void theZoomStopsAtHalfAnHour() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (int notch = 0; notch < 60; notch++) {
                wheel(0.5, -1);
            }
            arrive();

            assertTrue(time.getRange().getLength() >= 30 * 60_000 && time.getRange().getLength() < 40 * 60_000);
        });
    }

    @Test
    void aSeriesHiddenWhileZoomedInFitsTheValuesToTheOthers() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            wheel(0.8, -3);
            arrive();
            assertTrue(values.getUpperBound() > 1000);
            DefaultXYDataset others = new DefaultXYDataset();
            others.addSeries("Escrows", new double[][]{{0, 30 * DAY}, {20, 20}});

            plot.setDataset(others);
            navigator.fitValues();
            arrive();

            assertEquals(21, values.getUpperBound(), 1e-6);
            plot.setDataset(new DefaultXYDataset());
            navigator.fitValues();
            arrive();
            assertEquals(21, values.getUpperBound(), 1e-6, "with every series hidden the scale stays");
        });
    }

    @Test
    void zoomingInKeepsThePointUnderTheMouseInPlace() {
        Range zoomed = ChartTimeNavigator.zoom(new Range(0, 100), 80, 0.5);

        assertEquals(new Range(40, 90), zoomed);
        assertEquals(0.8, (80 - zoomed.getLowerBound()) / zoomed.getLength(), 1e-9,
                "the anchor stays at 80% of the width, like before the zoom");
    }

    @Test
    void aZoomedWindowIsMovedBackInsideTheData() {
        Range full = new Range(0, 100);

        assertEquals(new Range(0, 20), ChartTimeNavigator.keepInside(new Range(-15, 5), full));
        assertEquals(new Range(80, 100), ChartTimeNavigator.keepInside(new Range(90, 110), full));
        assertEquals(new Range(30, 50), ChartTimeNavigator.keepInside(new Range(30, 50), full));
    }

    @Test
    void aWindowWiderThanTheDataShowsAllOfIt() {
        assertEquals(new Range(0, 100), ChartTimeNavigator.keepInside(new Range(-50, 150), new Range(0, 100)));
    }

    @Test
    void aZoomBetweenTwoSnapshotsStillScalesToTheLineCrossingIt() {
        DefaultXYDataset dataset = new DefaultXYDataset();
        dataset.addSeries("Total", new double[][]{{0, 10, 20, 30}, {900, 50, 7, 900}});

        Range values = ChartTimeNavigator.valuesAround(dataset, new Range(11, 19));

        assertEquals(7 - 43 * 0.05, values.getLowerBound(), 1e-9);
        assertEquals(50 + 43 * 0.05, values.getUpperBound(), 1e-9,
                "only the neighbours of the empty window count, not the far-away 900s");
    }

    @Test
    void theValueAxisNeverDropsBelowZeroForIskAmounts() {
        DefaultXYDataset dataset = new DefaultXYDataset();
        dataset.addSeries("Escrows", new double[][]{{0, 10}, {0, 0}});
        dataset.addSeries("Total", new double[][]{{0, 10}, {200, 240}});

        assertEquals(0, ChartTimeNavigator.valuesAround(dataset, new Range(0, 10)).getLowerBound());
    }

    @Test
    void tooltipValuesShowTwoDecimalsWithoutTrailingZeros() {
        CompactIskNumberFormat tooltip = new CompactIskNumberFormat(2);

        assertEquals("147.24B", tooltip.format(147_239_000_000d));
        assertEquals("5B", tooltip.format(5_000_000_000d));
        assertEquals("1.5M", tooltip.format(1_500_000d));
        assertEquals("150B", new CompactIskNumberFormat().format(150_000_000_000d));
    }
}
