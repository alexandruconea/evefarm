package com.evefarm.ui;

import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.stream.IntStream;

final class PictureBands {

    interface Painter {

        void paint(Graphics2D g, int top, int bottom);
    }

    static final RenderingHints.Key PICTURE = new PictureKey();
    private static final int BANDS = 16;

    static void paint(BufferedImage picture, int bands, Painter painter) {
        IntStream.range(0, bands).parallel().forEach(band -> {
            int top = picture.getHeight() * band / bands;
            int bottom = picture.getHeight() * (band + 1) / bands;
            if (top == bottom) {
                return;
            }
            Graphics2D g = picture.getSubimage(0, top, picture.getWidth(), bottom - top).createGraphics();
            g.translate(0, -top);
            painter.paint(g, top, bottom);
            g.dispose();
        });
    }

    static void paint(Graphics2D target, Consumer<Graphics2D> painter) {
        if (!(target.getRenderingHint(PICTURE) instanceof BufferedImage picture)) {
            painter.accept(target);
            return;
        }
        AffineTransform transform = target.getTransform();
        Shape clip = target.getClip();
        Composite composite = target.getComposite();
        RenderingHints hints = target.getRenderingHints();
        paint(picture, BANDS, (g, top, bottom) -> {
            g.transform(transform);
            g.setRenderingHints(hints);
            g.setComposite(composite);
            if (clip != null) {
                g.clip(clip);
            }
            painter.accept(g);
        });
    }

    private static final class PictureKey extends RenderingHints.Key {

        PictureKey() {
            super(0);
        }

        @Override
        public boolean isCompatibleValue(Object value) {
            return value instanceof BufferedImage;
        }
    }

    private PictureBands() {
    }
}
