package com.evefarm.ui;

import com.formdev.flatlaf.util.Animator;
import com.formdev.flatlaf.util.CubicBezierEasing;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Rectangle2D;

final class Glow {

    private static final int MILLIS = 160;
    private static final int LINE = 2;
    private static final float[] HALO = {0.37f, 0.32f, 0.27f, 0.22f, 0.17f, 0.13f, 0.09f};
    private static final int ENDS = 6;
    private static final int TIP = 2;
    private static final int RISE = 28;
    private static final int RISING = 64;
    private static final int THIN = 200;

    private final JComponent on;
    private final Runnable changed;
    private final Animator animator;
    private float from;
    private float level;
    private float wanted;

    Glow(JComponent on) {
        this(on, on::repaint);
    }

    Glow(JComponent on, Runnable changed) {
        this.on = on;
        this.changed = changed;
        animator = new Animator(MILLIS, share -> shine(from + (wanted - from) * share));
        animator.setInterpolator(CubicBezierEasing.EASE_OUT);
    }

    void light(boolean lit) {
        float next = lit ? 1 : 0;
        if (next == wanted) {
            return;
        }
        wanted = next;
        animator.cancel();
        if (on.isShowing() && Animator.useAnimation()) {
            from = level;
            animator.start();
        } else {
            shine(wanted);
        }
    }

    private void shine(float newLevel) {
        level = newLevel;
        changed.run();
    }

    float level() {
        return level;
    }

    static void line(Graphics2D g, Color color, int x, int y, int width, float level) {
        if (level <= 0 || width <= 0) {
            return;
        }
        for (int far = 1; far <= HALO.length; far++) {
            int alpha = Math.round(255 * HALO[far - 1] * level);
            g.setPaint(fading(color, x - ENDS, width + 2 * ENDS, alpha));
            g.fillRect(x - ENDS, y - far, width + 2 * ENDS, 1);
            g.fillRect(x - ENDS, y + LINE - 1 + far, width + 2 * ENDS, 1);
        }
        g.setColor(UiColors.withAlpha(UiColors.blend(Color.WHITE, color, 0.25), Math.round(255 * level)));
        g.fillRect(x, y, width, LINE);
    }

    static void rise(Graphics2D graphics, Color color, int x, int y, int width, float level) {
        if (level <= 0 || width <= 0) {
            return;
        }
        int tall = Math.min(RISE, width * 3 / 5);
        Graphics2D g = (Graphics2D) graphics.create(x, y - tall, width, tall + 1);
        g.setPaint(fading(color, 0, width, Math.min(255, Math.round(THIN * level))));
        g.fillRect(0, tall, width, 1);
        g.translate(width / 2.0, tall);
        g.scale(width / 2.0, tall);
        g.setPaint(new RadialGradientPaint(0, 0, 1, new float[]{0, 1},
                new Color[]{UiColors.withAlpha(color, Math.round(RISING * level)), UiColors.withAlpha(color, 0)}));
        g.fill(new Rectangle2D.Double(-1, -1, 2, 1));
        g.dispose();
    }

    static void edge(Graphics2D g, Color color, int y, int width) {
        if (y < -HALO.length) {
            return;
        }
        for (int far = 1; far <= HALO.length; far++) {
            g.setColor(UiColors.withAlpha(color, Math.round(200 * HALO[far - 1])));
            g.fillRect(0, y + far, width, 1);
        }
        g.setColor(color);
        g.fillRect(0, y, width, 1);
    }

    static void bar(Graphics2D g, Color color, double y, double width, double height) {
        if (width <= 0) {
            return;
        }
        g.setColor(UiColors.withAlpha(color, 38));
        g.fill(new Rectangle2D.Double(0, y - 1, width + 1, height + 2));
        g.setPaint(new GradientPaint(0, 0, UiColors.withAlpha(color, 110), (float) Math.max(1, width), 0, color));
        g.fill(new Rectangle2D.Double(0, y, width, height));
        g.setColor(UiColors.blend(Color.WHITE, color, 0.6));
        g.fill(new Rectangle2D.Double(width - TIP, y, TIP, height));
    }

    private static LinearGradientPaint fading(Color color, int x, int width, int alpha) {
        float end = Math.min(0.49f, 2f * ENDS / width);
        Color none = UiColors.withAlpha(color, 0);
        Color lit = UiColors.withAlpha(color, alpha);
        return new LinearGradientPaint(x, 0, x + width, 0, new float[]{0, end, 1 - end, 1},
                new Color[]{none, lit, lit, none});
    }
}
