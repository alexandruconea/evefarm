package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import java.awt.Dimension;
import java.awt.Window;

final class AbyssIgnoredItemsDialog extends JDialog {

    private record Item(int typeId, String name) {
    }

    private final AppContext appContext;
    private final DefaultListModel<Item> model = new DefaultListModel<>();
    private final JList<Item> list;
    private final JButton stopButton = new JButton("Stop Ignoring", Icons.REMOVE);
    private boolean changed;

    private AbyssIgnoredItemsDialog(Window owner, AppContext appContext) {
        super(owner, "Items Ignored as Loot", ModalityType.APPLICATION_MODAL);
        this.appContext = appContext;
        list = TileList.of(model, item -> new TileList.Look(appContext.itemIconService.liveImage(
                EveImage.item(item.typeId()), ItemIconService.RENDER_SIZE), item.name()));
        buildUi();
        reload();
        pack();
        setLocationRelativeTo(owner);
    }

    static boolean showDialog(Window owner, AppContext appContext) {
        AbyssIgnoredItemsDialog dialog = new AbyssIgnoredItemsDialog(owner, appContext);
        dialog.setVisible(true);
        return dialog.changed;
    }

    private void buildUi() {
        list.setToolTipText("These items are never counted as Abyss loot, for example your own ammo. To add one, "
                + "right-click it in the loot of a run and choose Always Ignore.");
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.addListSelectionListener(e -> stopButton.setEnabled(!list.isSelectionEmpty()));
        EmptyHint.in(list, "Nothing is ignored.\nTo ignore an item, right-click it in the loot\nof a run and choose "
                + "Always Ignore.");
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(380, 220));

        stopButton.setEnabled(false);
        stopButton.addActionListener(e -> stopIgnoring());
        Dialogs.fill(this, scroll, Dialogs.closing(this, stopButton, Dialogs.close(this)));
    }

    private void reload() {
        model.clear();
        appContext.abyssalRunDao.listIgnoredItems().forEach((typeId, name) -> model.addElement(new Item(typeId, name)));
    }

    private void stopIgnoring() {
        for (Item item : list.getSelectedValuesList()) {
            appContext.abyssalRunDao.unignoreItem(item.typeId());
            changed = true;
        }
        reload();
    }
}
