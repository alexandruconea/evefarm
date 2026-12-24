package com.evefarm.ui;

import com.evefarm.util.Browser;

import javax.swing.JOptionPane;
import javax.swing.JTable;

final class ZkillboardLinks {

    private ZkillboardLinks() {
    }

    static void install(JTable table) {
        LinkCells.install(table, ZkillboardLink.class, Icons.KILLBOARD, link -> open(table, link));
    }

    private static void open(JTable table, ZkillboardLink link) {
        try {
            Browser.open(link.url());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(table, "Couldn't open the browser:\n" + link.url(),
                    "zKillboard", JOptionPane.WARNING_MESSAGE);
        }
    }
}
