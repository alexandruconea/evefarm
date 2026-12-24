package com.evefarm.ui;

final class StarMapCamera {

    private static final double MAX_SCALE = 150;
    private static final double FIT_MARGIN = 0.94;
    private static final double AREA_EDGE = 56;
    private static final double IN_SIGHT = 0.8;
    private static final double FLIGHT_MILLIS = 380;
    private static final double LONG_FLIGHT_MILLIS = 700;
    private static final double ZOOM_MILLIS = 55;

    record Spot(double x, double y, double scale) {

        static final Spot WHOLE_MAP = new Spot(0, 0, 0);
    }

    private record Flight(double fromX, double fromY, double fromScale, double toX, double toY, double toScale,
                          double climb, double millis) {
    }

    private double worldWidth;
    private double worldHeight;
    private double width = 1;
    private double height = 1;
    private double x;
    private double y;
    private double scale = 1;
    private boolean wholeMap = true;
    private Flight flight;
    private double flown;
    private double wantedScale;
    private double anchorX;
    private double anchorY;
    private double anchorWorldX;
    private double anchorWorldY;
    private boolean zooming;

    void world(double width, double height) {
        if (width == worldWidth && height == worldHeight) {
            return;
        }
        worldWidth = width;
        worldHeight = height;
        showWholeMap();
    }

    void resize(double newWidth, double newHeight) {
        if (newWidth == width && newHeight == height) {
            return;
        }
        width = Math.max(1, newWidth);
        height = Math.max(1, newHeight);
        if (wholeMap && flight == null) {
            showWholeMap();
        }
    }

    private void showWholeMap() {
        x = 0;
        y = 0;
        scale = wholeMapScale();
        wholeMap = true;
        flight = null;
        zooming = false;
    }

    private double wholeMapScale() {
        return fitting(worldWidth, worldHeight);
    }

    private double fitting(double areaWidth, double areaHeight) {
        double fit = Math.min(width / Math.max(1, areaWidth), height / Math.max(1, areaHeight)) * FIT_MARGIN;
        return Math.min(MAX_SCALE, fit);
    }

    void flyToWholeMap() {
        fly(0, 0, wholeMapScale());
        wholeMap = true;
    }

    void flyTo(double toX, double toY, double toScale) {
        fly(toX, toY, clampScale(toScale));
    }

    void flyTo(Spot spot) {
        if (spot.equals(Spot.WHOLE_MAP)) {
            flyToWholeMap();
        } else {
            flyTo(spot.x(), spot.y(), spot.scale());
        }
    }

    Spot destination() {
        if (wholeMap) {
            return Spot.WHOLE_MAP;
        }
        if (flight != null) {
            return new Spot(flight.toX(), flight.toY(), flight.toScale());
        }
        return zooming ? new Spot(insideX(anchorWorldX - (anchorX - width / 2) / wantedScale),
                insideY(anchorWorldY - (anchorY - height / 2) / wantedScale), wantedScale) : new Spot(x, y, scale);
    }

    boolean shows(Spot spot, double worldX, double worldY) {
        return spot.equals(Spot.WHOLE_MAP) || Math.abs(worldX - spot.x()) * spot.scale() <= IN_SIGHT * width / 2
                && Math.abs(worldY - spot.y()) * spot.scale() <= IN_SIGHT * height / 2;
    }

    void flyToArea(double minX, double minY, double maxX, double maxY, double closest) {
        fly((minX + maxX) / 2, (minY + maxY) / 2, clampScale(Math.min(closest,
                Math.min(inside(width) / Math.max(1, maxX - minX), inside(height) / Math.max(1, maxY - minY)))));
    }

    private static double inside(double length) {
        return Math.max(length / 2, length - 2 * AREA_EDGE);
    }

    private void fly(double toX, double toY, double toScale) {
        double apart = Math.hypot(toX - x, toY - y);
        double level = Math.sqrt(scale * toScale);
        double climb = Math.max(0, Math.log(level * apart / Math.min(width, height)));
        boolean far = climb > 0 && Math.min(scale, toScale) * apart > 1.5 * Math.min(width, height);
        flight = new Flight(x, y, scale, toX, toY, toScale, far ? climb : 0,
                far ? LONG_FLIGHT_MILLIS : FLIGHT_MILLIS);
        flown = 0;
        zooming = false;
        wholeMap = false;
    }

    void zoomAt(double screenX, double screenY, double factor) {
        double from = zooming ? wantedScale : scale;
        flight = null;
        wantedScale = clampScale(from * factor);
        anchorX = screenX;
        anchorY = screenY;
        anchorWorldX = worldX(screenX);
        anchorWorldY = worldY(screenY);
        zooming = true;
        wholeMap = false;
    }

    void pan(double screenDx, double screenDy) {
        flight = null;
        zooming = false;
        wholeMap = false;
        moveTo(x - screenDx / scale, y - screenDy / scale);
    }

    private void moveTo(double newX, double newY) {
        x = insideX(newX);
        y = insideY(newY);
    }

    private double insideX(double wanted) {
        return Math.clamp(wanted, -worldWidth / 2, worldWidth / 2);
    }

    private double insideY(double wanted) {
        return Math.clamp(wanted, -worldHeight / 2, worldHeight / 2);
    }

    private double clampScale(double wanted) {
        return Math.clamp(wanted, Math.min(wholeMapScale() * 0.8, MAX_SCALE), MAX_SCALE);
    }

    boolean isMoving() {
        return flight != null || zooming;
    }

    boolean isFlying() {
        return flight != null;
    }

    void step(double millis) {
        if (flight != null) {
            continueFlight(millis);
        } else if (zooming) {
            double left = Math.log(wantedScale / scale) * Math.exp(-millis / ZOOM_MILLIS);
            boolean arrived = Math.abs(left) < 0.002;
            scale = arrived ? wantedScale : wantedScale / Math.exp(left);
            moveTo(anchorWorldX - (anchorX - width / 2) / scale, anchorWorldY - (anchorY - height / 2) / scale);
            zooming = !arrived;
        }
    }

    void finish() {
        while (isMoving()) {
            step(LONG_FLIGHT_MILLIS);
        }
    }

    private void continueFlight(double millis) {
        flown = Math.min(1, flown + millis / flight.millis());
        double eased = flown * flown * (3 - 2 * flown);
        double start = Math.log(flight.fromScale());
        double end = Math.log(flight.toScale());
        scale = Math.exp(start + (end - start) * eased - 4 * eased * (1 - eased) * flight.climb());
        double way = eased;
        double difference = 1 / flight.toScale() - 1 / flight.fromScale();
        if (flight.climb() == 0 && Math.abs(end - start) > 0.01) {
            way = (1 / scale - 1 / flight.fromScale()) / difference;
        }
        x = flight.fromX() + (flight.toX() - flight.fromX()) * way;
        y = flight.fromY() + (flight.toY() - flight.fromY()) * way;
        if (flown >= 1) {
            x = flight.toX();
            y = flight.toY();
            scale = flight.toScale();
            flight = null;
        }
    }

    double scale() {
        return scale;
    }

    double screenX(double worldX) {
        return (worldX - x) * scale + width / 2;
    }

    double screenY(double worldY) {
        return (worldY - y) * scale + height / 2;
    }

    double worldX(double screenX) {
        return (screenX - width / 2) / scale + x;
    }

    double worldY(double screenY) {
        return (screenY - height / 2) / scale + y;
    }
}
