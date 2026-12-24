package com.evefarm.ui;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.formdev.flatlaf.extras.FlatSVGUtils;

import javax.swing.Icon;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

final class AppIcon {

    private static final int[] LINUX_TRAY_SIZES = {16, 22, 24, 32, 44, 48, 64};

    private AppIcon() {
    }

    static List<Image> ofWindows() {
        return FlatSVGUtils.createWindowIconImages("/icons/app-icon.svg");
    }

    static Icon onLight(int size) {
        return new FlatSVGIcon("icons/app-icon-on-light.svg", size, size);
    }

    static List<BufferedImage> ofLinuxTray() {
        return Arrays.stream(LINUX_TRAY_SIZES).mapToObj(AppIcon::ofTray).toList();
    }

    static BufferedImage ofTray(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        Icon icon = new FlatSVGIcon("icons/tray-icon.svg", size, size);
        double scale = (double) size / icon.getIconWidth();
        g.scale(scale, scale);
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return image;
    }
}
