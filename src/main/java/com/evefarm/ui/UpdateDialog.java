package com.evefarm.ui;

import com.evefarm.service.UpdateCategories;
import com.evefarm.ui.DataUpdater.Category;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class UpdateDialog extends JDialog {

    private static final Dimension NOW_BUTTON_SIZE = new Dimension(100, 26);
    private static final Dimension LARGEST_LIST = new Dimension(420, 460);
    private static final int SCROLL_BAR_ROOM = 12;

    private record Row(Category category, JCheckBox box, JButton nowButton) {
    }

    private final DataUpdater updater;
    private final List<Row> rows = new ArrayList<>();
    private final Runnable refreshListener = this::refresh;
    private final Timer countdown = new Timer(1000, e -> refresh());

    private final JCheckBox allBox = new JCheckBox("All");
    private final JRadioButton firstCharacterRadio = new JRadioButton("First Character");
    private final JRadioButton allCharactersRadio = new JRadioButton("All Characters", true);
    private final JButton updateButton = new JButton("Update", Icons.REFRESH);

    UpdateDialog(Window owner, DataUpdater updater) {
        super(owner, "Update", ModalityType.APPLICATION_MODAL);
        this.updater = updater;
        buildUi();
        refresh();
        updater.addListener(refreshListener);
        countdown.start();
        pack();
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        ButtonGroup scopeGroup = new ButtonGroup();
        scopeGroup.add(firstCharacterRadio);
        scopeGroup.add(allCharactersRadio);

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, SCROLL_BAR_ROOM));
        for (Category category : updater.categories()) {
            list.add(row(category));
        }

        allBox.addActionListener(e -> {
            for (Row row : rows) {
                if (row.box().isEnabled()) {
                    row.box().setSelected(allBox.isSelected());
                }
            }
        });

        updateButton.setDisabledIcon(Icons.disabled(Icons.REFRESH));
        updateButton.setToolTipText("Updates the ticked lines in the background and closes this window. The round "
                + "button at the right of the tabs spins until it's done");
        updateButton.addActionListener(e -> runUpdate());

        JScrollPane scrollPane = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setPreferredSize(new Dimension(LARGEST_LIST.width,
                Math.min(list.getPreferredSize().height, LARGEST_LIST.height)));

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.add(Rows.of(12, allBox, firstCharacterRadio, allCharactersRadio), BorderLayout.NORTH);
        content.add(scrollPane, BorderLayout.CENTER);
        Dialogs.fill(this, content, Dialogs.confirming(this, updateButton, Dialogs.close(this)));
    }

    private JPanel row(Category category) {
        JCheckBox box = new JCheckBox(category.label(), true);
        box.addActionListener(e -> syncAllBox());
        if (UpdateCategories.TRACKER.equals(category.key())) {
            box.setToolTipText("Wallet, net worth, skill points and the other values of the Tracker");
        }
        JButton nowButton = new JButton("Now", Icons.PLAY);
        nowButton.setPreferredSize(NOW_BUTTON_SIZE);
        nowButton.setDisabledIcon(Icons.disabled(Icons.PLAY));
        nowButton.addActionListener(e -> updater.update(List.of(category.key()), firstCharacterRadio.isSelected()));
        rows.add(new Row(category, box, nowButton));

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(1, 0, 1, 0));
        panel.add(box, BorderLayout.CENTER);
        panel.add(nowButton, BorderLayout.EAST);
        return panel;
    }

    private void refresh() {
        Instant now = Instant.now();
        boolean anyReady = false;
        for (Row row : rows) {
            boolean pending = updater.isPending(row.category());
            Instant readyAt = updater.readyAt(row.category());
            boolean ready = !pending && !now.isBefore(readyAt);
            row.box().setEnabled(ready);
            row.nowButton().setEnabled(ready);
            row.nowButton().setText(pending ? "Updating" : ready ? "Now"
                    : formatRemaining(Duration.between(now, readyAt)));
            anyReady |= ready;
        }
        allBox.setEnabled(anyReady);
        updateButton.setEnabled(anyReady);
        syncAllBox();
    }

    private void syncAllBox() {
        allBox.setSelected(allTicked(rows.stream().map(Row::box).toList()));
    }

    static boolean allTicked(List<JCheckBox> boxes) {
        List<JCheckBox> enabled = boxes.stream().filter(JCheckBox::isEnabled).toList();
        return !enabled.isEmpty() && enabled.stream().allMatch(JCheckBox::isSelected);
    }

    static String formatRemaining(Duration duration) {
        long totalSeconds = Math.max(0, duration.getSeconds());
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%dh %02dm", hours, minutes);
        }
        if (minutes > 0) {
            return String.format(Locale.US, "%dm %02ds", minutes, seconds);
        }
        return String.format(Locale.US, "%ds", seconds);
    }

    private void runUpdate() {
        List<String> keys = rows.stream()
                .filter(row -> row.box().isSelected() && row.box().isEnabled())
                .map(row -> row.category().key())
                .toList();
        updater.update(keys, firstCharacterRadio.isSelected());
        dispose();
    }

    @Override
    public void dispose() {
        countdown.stop();
        updater.removeListener(refreshListener);
        super.dispose();
    }
}
