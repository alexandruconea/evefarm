package com.evefarm.ui;

import com.evefarm.ui.StarMapCamera.Spot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapCameraTest {

    private final StarMapCamera camera = new StarMapCamera();

    @BeforeEach
    void setUp() {
        camera.resize(1_000, 600);
        camera.world(180, 210);
    }

    @Test
    void theWholeMapFitsTheWindowAndGrowsWithIt() {
        assertEquals(500, camera.screenX(0), 1e-9);
        assertEquals(300, camera.screenY(0), 1e-9);
        assertTrue(camera.screenY(-105) > 0 && camera.screenY(105) < 600);
        double before = camera.scale();

        camera.resize(2_000, 1_200);

        assertEquals(2 * before, camera.scale(), 1e-9);
        assertEquals(1_000, camera.screenX(0), 1e-9);
    }

    @Test
    void zoomingKeepsThePlaceUnderThePointer() {
        double x = camera.worldX(300);
        double y = camera.worldY(200);
        double before = camera.scale();

        camera.zoomAt(300, 200, 2);
        camera.step(8);
        camera.zoomAt(300, 200, 2);
        while (camera.isMoving()) {
            camera.step(8);
            assertEquals(300, camera.screenX(x), 1e-6);
            assertEquals(200, camera.screenY(y), 1e-6);
        }

        assertEquals(4 * before, camera.scale(), 1e-9);
        camera.resize(800, 500);
        assertEquals(4 * before, camera.scale(), 1e-9, "a zoomed map keeps its size when the window changes");
    }

    @Test
    void aNewMapOfTheSameSizeKeepsYourPlace() {
        camera.flyTo(20, 30, 40);
        camera.world(180, 210);
        assertTrue(camera.isFlying());
        camera.finish();
        camera.world(180, 210);
        assertAt(20, 30, 40);

        camera.world(200, 210);

        assertEquals(Spot.WHOLE_MAP, camera.destination());
        assertFalse(camera.isFlying());
    }

    @Test
    void zoomingStopsAtItsLimits() {
        double whole = camera.scale();

        camera.zoomAt(500, 300, 1e9);
        camera.finish();
        assertEquals(150, camera.scale(), 1e-9);

        camera.zoomAt(500, 300, 1e-9);
        camera.finish();
        assertEquals(0.8 * whole, camera.scale(), 1e-9);
    }

    @Test
    void aFlightEndsWhereItWasSentAndALongOneRisesOnTheWay() {
        camera.flyTo(-80, -90, 50);
        camera.finish();
        assertAt(-80, -90, 50);

        camera.flyTo(80, 90, 50);
        double lowest = camera.scale();
        while (camera.isMoving()) {
            camera.step(16);
            lowest = Math.min(lowest, camera.scale());
        }

        assertAt(80, 90, 50);
        assertTrue(lowest < 10, "rose to " + lowest);
    }

    @Test
    void aShortFlightDoesNotRise() {
        camera.flyTo(0, 0, 50);
        camera.finish();

        camera.flyTo(2, 1, 50);
        while (camera.isMoving()) {
            camera.step(16);
            assertEquals(50, camera.scale(), 1e-9);
        }

        assertAt(2, 1, 50);
    }

    @Test
    void anAreaIsShownWholeButNotTooClose() {
        camera.flyToArea(-40, -20, 40, 20, 52);
        camera.finish();
        assertTrue(camera.screenX(-40) >= 0 && camera.screenX(40) <= 1_000);
        assertTrue(camera.screenY(-20) >= 0 && camera.screenY(20) <= 600);
        assertTrue(camera.scale() > 9);

        camera.flyToArea(10, 10, 10, 10, 52);
        camera.finish();
        assertAt(10, 10, 52);
    }

    @Test
    void whatIsAtTheEndsOfAnAreaStaysAwayFromTheEdges() {
        camera.flyToArea(-40, -20, 40, 20, 52);
        camera.finish();
        assertEquals(56, camera.screenX(-40), 1e-9);
        assertEquals(1_000 - 56, camera.screenX(40), 1e-9);

        camera.flyToArea(-10, -60, 10, 60, 52);
        camera.finish();
        assertEquals(56, camera.screenY(-60), 1e-9);

        camera.resize(1_000, 160);
        camera.flyToArea(-10, -20, 10, 20, 52);
        camera.finish();
        assertEquals(40, camera.screenY(-20), 1e-9);
    }

    @Test
    void theMapCanNotBeDraggedOutOfSight() {
        camera.pan(100_000, -100_000);

        assertEquals(-90, camera.worldX(500), 1e-9);
        assertEquals(105, camera.worldY(300), 1e-9);
    }

    @Test
    void draggingStopsAFlight() {
        camera.flyTo(80, 90, 50);
        camera.step(50);

        camera.pan(10, 0);

        assertFalse(camera.isMoving());
    }

    @Test
    void aFlightIsKnownByTheSpotItEndsAt() {
        assertEquals(Spot.WHOLE_MAP, camera.destination());

        camera.flyTo(40, 30, 50);
        assertEquals(new Spot(40, 30, 50), camera.destination());
        camera.step(16);
        assertEquals(new Spot(40, 30, 50), camera.destination());
        camera.finish();
        assertEquals(new Spot(40, 30, 50), camera.destination());

        camera.zoomAt(700, 200, 2);
        Spot zoomed = camera.destination();
        camera.step(8);
        assertEquals(zoomed.scale(), camera.destination().scale(), 1e-9);
        camera.finish();
        assertAt(zoomed.x(), zoomed.y(), zoomed.scale());

        camera.pan(10, 0);
        assertNotEquals(zoomed, camera.destination());
        camera.flyTo(Spot.WHOLE_MAP);
        assertEquals(Spot.WHOLE_MAP, camera.destination());
    }

    @Test
    void theCameraFliesBackToASpotItWasAt() {
        double whole = camera.scale();
        camera.flyTo(new Spot(-20, 15, 70));
        camera.finish();
        assertAt(-20, 15, 70);

        camera.flyTo(Spot.WHOLE_MAP);
        camera.finish();

        assertAt(0, 0, whole);
    }

    @Test
    void aSpotShowsWhatIsNotAtTheEdgeOfTheWindow() {
        Spot spot = new Spot(10, 20, 50);

        assertTrue(camera.shows(spot, 10, 20));
        assertTrue(camera.shows(spot, 17.9, 24.7));
        assertFalse(camera.shows(spot, 18.1, 20));
        assertFalse(camera.shows(spot, 10, 15.1));
        assertTrue(camera.shows(Spot.WHOLE_MAP, 89, 104));
    }

    private void assertAt(double x, double y, double scale) {
        assertFalse(camera.isMoving());
        assertEquals(x, camera.worldX(500), 1e-9);
        assertEquals(y, camera.worldY(300), 1e-9);
        assertEquals(scale, camera.scale(), 1e-9);
    }
}
