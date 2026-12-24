package com.evefarm.ui;

import com.evefarm.model.BlueprintChoice;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.util.Completions;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.util.List;
import java.util.Locale;

final class BlueprintChooserDialog extends JDialog {

    private static final int MAX_SHOWN = 500;

    private final List<BlueprintChoice> choices;
    private final JTextField searchField = new JTextField();
    private final DefaultListModel<BlueprintChoice> listModel = new DefaultListModel<>();
    private final JList<BlueprintChoice> list;
    private final JLabel countLabel = UiColors.mutedLabel(" ");
    private final JButton chooseButton = new JButton("Choose", Icons.ADD);
    private BlueprintChoice chosen;

    BlueprintChooserDialog(Window owner, ItemIconService icons, List<BlueprintChoice> choices) {
        super(owner, "Choose a Blueprint", ModalityType.APPLICATION_MODAL);
        this.choices = choices;
        list = TileList.of(listModel, choice -> new TileList.Look(icons.liveImage(
                EveImage.blueprint(choice.blueprintId(), false), ItemIconService.RENDER_SIZE), choice.productName(),
                choice.groupName()));
        buildUi();
        filter();
        setSize(new Dimension(560, 600));
        setLocationRelativeTo(owner);
    }

    BlueprintChoice choose() {
        setVisible(true);
        return chosen;
    }

    private void buildUi() {
        Inputs.search(searchField, "Search by what it makes, for example Jaguar");
        List<String> products = Completions.shortestFirst(choices.stream().map(BlueprintChoice::productName));
        InlineCompletion.install(searchField, InlineCompletion.Use.SEARCH,
                typed -> Completions.ofSearch(typed, products));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        searchField.addActionListener(e -> {
            if (list.getSelectedValue() == null && !listModel.isEmpty()) {
                list.setSelectedIndex(0);
            }
            accept();
        });
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        EmptyHint.in(list, "No blueprint makes that.");
        list.addListSelectionListener(e -> chooseButton.setEnabled(list.getSelectedValue() != null));
        Clicks.twice(list, point -> PointedRow.thingAt(list, point), choice -> accept());

        chooseButton.setEnabled(false);
        chooseButton.addActionListener(e -> accept());
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.add(searchField, BorderLayout.NORTH);
        content.add(new JScrollPane(list), BorderLayout.CENTER);
        Dialogs.fill(this, content, countLabel, Dialogs.confirming(this, chooseButton, Dialogs.cancel(this)));
    }

    private void filter() {
        String text = searchField.getText().strip().toLowerCase(Locale.ROOT);
        listModel.clear();
        int matches = 0;
        for (BlueprintChoice choice : choices) {
            if (text.isEmpty() || choice.productName().toLowerCase(Locale.ROOT).contains(text)) {
                matches++;
                if (listModel.size() < MAX_SHOWN) {
                    listModel.addElement(choice);
                }
            }
        }
        countLabel.setText(matches > MAX_SHOWN ? matches + " blueprints - type to narrow the list"
                : matches + " blueprint" + (matches == 1 ? "" : "s"));
    }

    private void accept() {
        chosen = list.getSelectedValue();
        if (chosen != null) {
            dispose();
        }
    }
}
