package com.evefarm.ui;

import javax.swing.DefaultListModel;
import javax.swing.JList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class CheckList<T> {

    private final DefaultListModel<T> listModel = new DefaultListModel<>();
    private final JList<T> list;
    private final Set<String> checked = new LinkedHashSet<>();
    private final Function<T, String> key;

    public CheckList(List<T> items, Collection<String> checkedKeys, Function<T, String> key,
                     Function<T, String> label, Function<T, String> toolTip) {
        this.key = key;
        items.forEach(listModel::addElement);
        checked.addAll(checkedKeys);
        list = TileList.ofChecks(listModel, item -> new TileList.Check(label.apply(item), isChecked(item), 0,
                toolTip.apply(item)), item -> toggle(key.apply(item)));
    }

    private void toggle(String itemKey) {
        if (!checked.remove(itemKey)) {
            checked.add(itemKey);
        }
    }

    public JList<T> list() {
        return list;
    }

    public void move(int delta) {
        int index = list.getSelectedIndex();
        int target = index + delta;
        if (index < 0 || target < 0 || target >= listModel.size()) {
            return;
        }
        T item = listModel.remove(index);
        listModel.add(target, item);
        list.setSelectedIndex(target);
    }

    public void checkAll(boolean check) {
        checked.clear();
        if (check) {
            items().forEach(item -> checked.add(key.apply(item)));
        }
        list.repaint();
    }

    public List<T> items() {
        List<T> items = new ArrayList<>(listModel.size());
        for (int i = 0; i < listModel.size(); i++) {
            items.add(listModel.get(i));
        }
        return items;
    }

    public boolean isChecked(T item) {
        return checked.contains(key.apply(item));
    }
}
