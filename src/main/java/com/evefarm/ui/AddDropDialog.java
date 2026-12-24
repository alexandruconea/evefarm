package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.ItemType;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.util.Completions;
import com.evefarm.util.IskFormatter;
import com.evefarm.util.TypedNumber;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class AddDropDialog extends JDialog {

    record Result(ItemType item, int quantity, double unitPrice) {
    }

    private final AppContext appContext;
    private final String officerName;
    private final JTextField searchField = new JTextField(28);
    private final DefaultListModel<ItemType> itemModel = new DefaultListModel<>();
    private final JList<ItemType> itemList;
    private final JLabel listLabel = UiColors.mutedLabel(" ");
    private final JSpinner quantitySpinner = Inputs.whole(new SpinnerNumberModel(1, 1, 1_000_000, 1));
    private final JTextField priceField = new JTextField(16);
    private final JLabel priceHint = UiColors.mutedLabel(" ");
    private final JButton addButton = new JButton("Add", Icons.ADD);
    private final AtomicInteger searchGeneration = new AtomicInteger();
    private final AtomicInteger priceGeneration = new AtomicInteger();
    private final Timer searchDebounce;
    private final InlineCompletion completion;
    private Result result;

    private AddDropDialog(Window owner, AppContext appContext, String officerName) {
        super(owner, "Add Drop - " + officerName, ModalityType.APPLICATION_MODAL);
        this.appContext = appContext;
        this.officerName = officerName;
        this.itemList = TileList.of(itemModel, item -> new TileList.Look(appContext.itemIconService.liveImage(
                EveImage.item(item.typeId()), ItemIconService.RENDER_SIZE), item.typeName()));
        this.searchDebounce = new Timer(250, e -> runSearch());
        searchDebounce.setRepeats(false);
        this.completion = InlineCompletion.install(searchField, InlineCompletion.Use.SEARCH,
                typed -> Completions.ofSearch(typed, listedNames()));
        buildUi();
        runSearch();
        pack();
        setLocationRelativeTo(owner);
    }

    static Result showDialog(Window owner, AppContext appContext, String officerName) {
        AddDropDialog dialog = new AddDropDialog(owner, appContext, officerName);
        dialog.setVisible(true);
        return dialog.result;
    }

    private void buildUi() {
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                searchDebounce.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                searchDebounce.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                searchDebounce.restart();
            }
        });
        itemList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemList.setVisibleRowCount(14);
        itemList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onItemSelected(itemList.getSelectedValue());
            }
        });
        JScrollPane listScroll = new JScrollPane(itemList);
        listScroll.setPreferredSize(new Dimension(460, 300));

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(Inputs.search(searchField, "Search items") ? searchField
                : Rows.of(6, new JLabel("Search:"), searchField), BorderLayout.NORTH);
        top.add(listLabel, BorderLayout.SOUTH);

        Inputs.unit(priceField, "ISK");
        Inputs.hint(priceField, "1,250,000,000");
        Inputs.check(priceField, text -> parsePrice(text) != null);
        priceField.setToolTipText("The market price from your price provider - overwrite it with a sale price "
                + "if you like");
        JPanel form = new JPanel(new BorderLayout(0, 4));
        form.add(Rows.of(6, new JLabel("Quantity:"), quantitySpinner,
                new JLabel(Inputs.embedsIcons() ? "Unit price:" : "Unit price (ISK):"), priceField),
                BorderLayout.NORTH);
        form.add(priceHint, BorderLayout.SOUTH);

        addButton.setEnabled(false);
        addButton.addActionListener(e -> confirm());
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.add(top, BorderLayout.NORTH);
        content.add(listScroll, BorderLayout.CENTER);
        content.add(form, BorderLayout.SOUTH);
        Dialogs.fill(this, content, Dialogs.confirming(this, addButton, Dialogs.cancel(this)));
    }

    private List<String> listedNames() {
        return Collections.list(itemModel.elements()).stream().map(ItemType::typeName).toList();
    }

    private void runSearch() {
        String text = searchField.getText().trim();
        BackgroundLoader.load(searchGeneration, () -> text.isEmpty()
                ? appContext.officerService.suggestedDrops(officerName)
                : appContext.officerService.searchItems(text), items -> {
                    itemModel.clear();
                    items.forEach(itemModel::addElement);
                    items.stream().filter(item -> item.typeName().equalsIgnoreCase(text)).findFirst()
                            .ifPresent(item -> itemList.setSelectedValue(item, true));
                    completion.refresh();
                    if (items.isEmpty()) {
                        listLabel.setText(text.isEmpty()
                                ? "The item list isn't downloaded yet - run Scan Gamelogs once (needs internet)."
                                : "No items match \"" + text + "\".");
                    } else {
                        listLabel.setText(text.isEmpty()
                                ? officerName + "'s modules - type to search every item"
                                : items.size() + " matching items (officer modules first)");
                    }
                }, "the items matching \"" + text + "\"");
    }

    private void onItemSelected(ItemType item) {
        addButton.setEnabled(item != null);
        if (item == null) {
            return;
        }
        priceHint.setText("Looking up the market price...");
        BackgroundLoader.load(priceGeneration, () -> appContext.officerService.currentPrice(item.typeId()), price -> {
            if (price.isPresent()) {
                priceField.setText(IskFormatter.formatPlain(price.getAsDouble()));
                priceHint.setText(" ");
            } else {
                priceField.setText("");
                priceHint.setText("No market price for this item - type one in.");
            }
        }, "the price of " + item.typeName(), failure -> priceHint.setText("Couldn't look up a price - type one in."));
    }

    private void confirm() {
        ItemType item = itemList.getSelectedValue();
        if (item == null) {
            return;
        }
        Double price = parsePrice(priceField.getText());
        if (price == null) {
            Inputs.reject(priceField, "Enter a unit price in ISK, for example 1,250,000,000");
            return;
        }
        result = new Result(item, (Integer) quantitySpinner.getValue(), price);
        dispose();
    }

    static Double parsePrice(String text) {
        Double price = TypedNumber.amount(text);
        return price != null && price >= 0 ? price : null;
    }
}
