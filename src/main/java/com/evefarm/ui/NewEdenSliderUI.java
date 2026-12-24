package com.evefarm.ui;

import com.formdev.flatlaf.ui.FlatSliderUI;
import com.formdev.flatlaf.ui.FlatUIUtils;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

public final class NewEdenSliderUI extends FlatSliderUI {

    private static final int THICK = 5;
    private static final int THUMB = 5;

    public static ComponentUI createUI(JComponent slider) {
        return new NewEdenSliderUI();
    }

    @Override
    public void paintTrack(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        int top = trackRect.y + (trackRect.height - THICK) / 2;
        g.setColor(UiColors.themed("TextField.background", slider.getBackground()));
        g.fill(new Rectangle2D.Double(trackRect.x, top, trackRect.width, THICK));
        g.setColor(getTrackColor());
        g.draw(new Rectangle2D.Double(trackRect.x + 0.5, top + 0.5, trackRect.width - 1, THICK - 1));
        g.setColor(getTrackValueColor());
        g.fill(new Rectangle2D.Double(trackRect.x + 1, top + 1,
                thumbRect.x + thumbRect.width / 2.0 - trackRect.x - 1, THICK - 2));
        g.dispose();
    }

    @Override
    public void paintThumb(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        FlatUIUtils.setRenderingHints(g);
        int left = thumbRect.x + (thumbRect.width - THUMB) / 2;
        boolean lit = slider.isEnabled() && (thumbHover || thumbPressed || FlatUIUtils.isPermanentFocusOwner(slider));
        for (int far = lit ? 3 : 0; far > 0; far--) {
            g.setColor(UiColors.withAlpha(thumbColor, 40));
            g.fill(new Rectangle2D.Double(left - far, thumbRect.y - far, THUMB + 2 * far,
                    thumbRect.height + 2 * far));
        }
        g.setColor(stateColor(slider, thumbHover, thumbPressed, thumbColor, disabledThumbColor, null,
                hoverThumbColor, pressedThumbColor));
        g.fill(new Rectangle2D.Double(left, thumbRect.y, THUMB, thumbRect.height));
        g.dispose();
    }
}
