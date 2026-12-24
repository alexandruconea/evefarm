package com.evefarm.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompactToolTipsTest {

    @AfterEach
    void bringTheOrdinaryToolTipsBack() {
        UIManager.put("ToolTipUI", null);
    }

    @Test
    void shortTipsStayOnOneLine() {
        assertEquals("The ME of your component blueprints",
                CompactToolTips.compact("The ME of your component blueprints"));
    }

    @Test
    void longTipsWrapInANarrowBlock() {
        String compact = CompactToolTips.compact("Leave out what your characters already have: their assets as of "
                + "the last update, in the build system or anywhere <here> & there");

        assertTrue(compact.startsWith("<html><body style=\"width: "));
        assertTrue(compact.endsWith("anywhere &lt;here&gt; &amp; there</body></html>"));
    }

    @Test
    void lineBreaksAreKept() {
        assertTrue(CompactToolTips.compact("First line\nSecond line").contains("First line<br>Second line"));
    }

    private static String readOn(JToolTip tip) throws Exception {
        View page = (View) tip.getClientProperty(BasicHTML.propertyKey);
        return page.getDocument().getText(0, page.getDocument().getLength()).strip();
    }

    @Test
    void aNameGivenByAnotherPlayerIsNeverReadAsAWebPage() throws Exception {
        String name = "<html><img src=\"http://localhost:1/seen.png\">Free ISK";
        CompactToolTips.install();
        SwingUtilities.invokeAndWait(() -> {
            JToolTip tip = new JToolTip();
            tip.setTipText(name);
            assertEquals(CompactToolTips.compact(name), tip.getTipText());
            try {
                assertEquals(name, readOn(tip));
            } catch (Exception e) {
                throw new AssertionError(e);
            }

            tip.setTipText("Jita");
            assertEquals("Jita", tip.getTipText());
            tip.setTipText(null);
            assertNull(tip.getTipText());
        });
    }
}
