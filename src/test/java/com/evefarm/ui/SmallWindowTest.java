package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.esi.EsiHttpClient;
import com.evefarm.esi.LoyaltyApi;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockConstruction;

class SmallWindowTest {

    private static void everythingIsInSight(Function<AppContext, JComponent> page, String... expected)
            throws Exception {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        AppContext context;
        try (MockedConstruction<EsiHttpClient> ignoredClient = mockConstruction(EsiHttpClient.class);
             MockedConstruction<LoyaltyApi> ignoredApi = mockConstruction(LoyaltyApi.class)) {
            context = new AppContext(database);
        }
        List<String> names = new ArrayList<>();
        List<String> hidden = new ArrayList<>();
        JComponent[] shown = new JComponent[1];
        SwingUtilities.invokeAndWait(() -> {
            shown[0] = page.apply(context);
            shown[0].setSize(980, 600);
        });
        for (int pass = 0; pass < 5; pass++) {
            SwingUtilities.invokeAndWait(() -> layOut(shown[0]));
        }
        SwingUtilities.invokeAndWait(() -> look(shown[0], names, hidden));
        assertEquals(List.of(), hidden);
        assertTrue(names.containsAll(List.of(expected)), names::toString);
    }

    private static void layOut(Container parent) {
        parent.invalidate();
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layOut(container);
            }
        }
    }

    private static void look(Container parent, List<String> names, List<String> hidden) {
        for (Component child : parent.getComponents()) {
            if (!child.isVisible() || child instanceof JScrollPane) {
                continue;
            }
            if (child instanceof JComboBox || child instanceof JTextField
                    || child instanceof AbstractButton button && !button.getText().isBlank()) {
                JComponent control = (JComponent) child;
                String name = child instanceof AbstractButton button ? button.getText()
                        : child.getClass().getSimpleName() + " " + control.getToolTipText();
                names.add(name);
                if (control.getWidth() == 0 || !control.getVisibleRect().getSize().equals(control.getSize())) {
                    hidden.add(name);
                }
            } else if (child instanceof Container container) {
                look(container, names, hidden);
            }
        }
    }

    @Test
    void theHintOfTheCalculatorIsReadToTheEnd() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JComponent card = new IndustryResultCard().component();
            card.setSize(270, 200);
            layOut(card);
            Component hint = card.getComponent(0);
            assertTrue(hint.getWidth() >= hint.getPreferredSize().width, hint::toString);
        });
    }

    @Test
    void tracker() throws Exception {
        everythingIsInSight(TrackerPanel::new, "Show", "Skill Point Filters...", "Manage Snapshots...");
    }

    @Test
    void lpStoreOffers() throws Exception {
        everythingIsInSight(LpStorePanel::new, "Show Offers", "LP History...", "Record Purchase...", "Load...");
    }

    @Test
    void lpStoreReport() throws Exception {
        everythingIsInSight(context -> new MissionReportPanel(context, target -> {
        }), "Today", "Save Report...");
    }

    @Test
    void npcKills() throws Exception {
        everythingIsInSight(KillsPanel::new, "Show", "Export PDF...", "All Profiles");
        everythingIsInSight(SpawnsPanel::new, "Save as .txt...");
        everythingIsInSight(OfficersPanel::new, "Scan Gamelogs", "Add...", "Save");
    }

    @Test
    void whatToBuild() throws Exception {
        everythingIsInSight(context -> new WhatToBuildPanel(context, () -> null, ranked -> {
        }), "Other", "JComboBox Show only one category of products, such as Ship or Charge");
    }

    @Test
    void skills() throws Exception {
        everythingIsInSight(SkillsPanel::new, "From Skill Queue", "Copy as Text");
    }

    @Test
    void standings() throws Exception {
        everythingIsInSight(context -> new StandingsPanel(context, agent -> {
        }), "Save...", "Load...");
    }

    @Test
    void agents() throws Exception {
        everythingIsInSight(context -> new AgentsPanel(context, agent -> {
        }), "Refresh Agent Data...", "Show on Map");
    }

    @Test
    void map() throws Exception {
        everythingIsInSight(SmallWindowTest::map, "My characters", "Thera and Turnur", "Avoid",
                "JComboBox The security status of each system");
        everythingIsInSight(context -> {
            StarMapPanel map = map(context);
            sideTabs(map).setSelectedIndex(2);
            return map;
        }, "Clear", "Thera", "Turnur", "JComboBox The fewest jumps");
    }

    private static StarMapPanel map(AppContext context) {
        return new StarMapPanel(context, agent -> {
        });
    }

    private static JTabbedPane sideTabs(Container parent) {
        for (Component child : parent.getComponents()) {
            JTabbedPane found = child instanceof JTabbedPane tabs ? tabs
                    : child instanceof Container container ? sideTabs(container) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Test
    void abyss() throws Exception {
        everythingIsInSight(context -> new AbyssPanel(context, (title, text) -> {
        }), "Open the run window after each run");
    }
}
