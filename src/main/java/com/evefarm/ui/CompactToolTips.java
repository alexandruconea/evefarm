package com.evefarm.ui;

import com.evefarm.util.Text;

import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicHTML;
import java.beans.PropertyChangeListener;

public final class CompactToolTips {

    private static final String UI_KEY = "ToolTipUI";
    private static final String TEXT_PROPERTY = "tiptext";
    private static final String MADE_HERE = "CompactToolTips.text";
    private static final int LONG_TEXT = 60;
    private static final int WIDTH_PX = 260;
    private static final PropertyChangeListener COMPACT_TEXT = event -> {
        if (event.getSource() instanceof JToolTip tip && event.getNewValue() instanceof String text
                && !text.equals(tip.getClientProperty(MADE_HERE))) {
            String compact = compact(text);
            tip.putClientProperty(MADE_HERE, compact);
            tip.setTipText(compact);
        }
    };

    public static void install() {
        UIManager.put(UI_KEY, CompactToolTips.class.getName());
    }

    public static ComponentUI createUI(JComponent component) {
        component.removePropertyChangeListener(TEXT_PROPERTY, COMPACT_TEXT);
        component.addPropertyChangeListener(TEXT_PROPERTY, COMPACT_TEXT);
        return UIManager.getLookAndFeelDefaults().getUI(component);
    }

    static String compact(String text) {
        if (text.length() <= LONG_TEXT && text.indexOf('\n') < 0 && !BasicHTML.isHTMLString(text)) {
            return text;
        }
        return "<html><body style=\"width: " + WIDTH_PX + "px\">" + Text.escapeHtml(text).replace("\n", "<br>")
                + "</body></html>";
    }

    private CompactToolTips() {
    }
}
