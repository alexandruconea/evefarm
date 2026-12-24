package com.evefarm.ui.filter;

import com.evefarm.db.dao.SavedFilterDao;
import com.evefarm.ui.ComboSizing;
import com.evefarm.ui.FoldButton;
import com.evefarm.ui.Icons;
import com.evefarm.ui.InlineCompletion;
import com.evefarm.ui.Inputs;
import com.evefarm.ui.Tile;
import com.evefarm.ui.UiColors;
import com.evefarm.ui.WrapFlowLayout;
import com.evefarm.util.Text;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

public final class FilterBarPanel extends JPanel {

    private static final String FILTERS = "Filters";
    private static final int GAP = 4;

    private final String panelKey;
    private final List<String> columnNames;
    private final SavedFilterDao savedFilterDao;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<FilterRow> rows = new ArrayList<>();
    private final JPanel rowsPanel = Tile.open(null);
    private final JTextField searchField = new JTextField(18);
    private final boolean iconInSearchField;
    private final JToggleButton filtersButton = new FoldButton(FILTERS);
    private final JLabel countLabel = new JLabel(" ");
    private final RowSorter<? extends TableModel> allRows;
    private Runnable onFilterChanged = () -> {
    };
    private boolean loading;

    private record Saved(String search, List<FilterCondition> conditions) {
    }

    public FilterBarPanel(String panelKey, List<String> columnNames, JTable table,
                          RowSorter<? extends TableModel> allRows, SavedFilterDao savedFilterDao) {
        super(new BorderLayout(0, GAP));
        this.panelKey = panelKey;
        this.columnNames = columnNames;
        this.allRows = allRows;
        this.savedFilterDao = savedFilterDao;

        iconInSearchField = Inputs.search(searchField, "Search");
        ComboSizing.input(searchField);
        searchField.setToolTipText("Shows only the rows that contain this text in any column. Tab writes the rest "
                + "shown in gray");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                fireChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                fireChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                fireChanged();
            }
        });
        InlineCompletion.install(searchField, InlineCompletion.Use.SEARCH,
                typed -> CellCompletion.ofSearch(typed, allRows, table));
        filtersButton.setIcon(Icons.FILTER);
        filtersButton.setToolTipText("Filters by column, such as Amount greater than 1,000,000");
        filtersButton.addActionListener(e -> showRows(filtersButton.isSelected()));
        JButton clearButton = new JButton("Clear", Icons.CLEAR);
        clearButton.setToolTipText("Clears the search and the filters");
        clearButton.addActionListener(e -> clearAll());
        JButton saveButton = new JButton("Save...", Icons.SAVE);
        saveButton.addActionListener(e -> saveCurrentFilter());
        JButton loadButton = new JButton("Load...", Icons.LOAD);
        loadButton.addActionListener(e -> loadSavedFilter());

        for (AbstractButton button : List.of(filtersButton, clearButton, saveButton, loadButton)) {
            button.putClientProperty("JButton.buttonType", "toolBarButton");
            button.setFocusable(false);
        }
        countLabel.setForeground(UiColors.muted());
        countLabel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));

        JPanel toolbar = new JPanel(new WrapFlowLayout(2, 2));
        if (!iconInSearchField) {
            JLabel searchLabel = new JLabel("Search:", Icons.SEARCH, SwingConstants.LEADING);
            searchLabel.setLabelFor(searchField);
            searchLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
            toolbar.add(searchLabel);
        }
        toolbar.add(searchField);
        toolbar.add(filtersButton);
        toolbar.add(clearButton);
        toolbar.add(saveButton);
        toolbar.add(loadButton);
        toolbar.add(countLabel);

        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        rowsPanel.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        showRows(false);
        add(toolbar, BorderLayout.NORTH);
        add(rowsPanel, BorderLayout.CENTER);

        addRow(new FilterCondition());
    }

    private String complete(FilterCondition condition) {
        return CellCompletion.ofFilter(condition, columnNames, allRows.getModel());
    }

    private void showRows(boolean show) {
        filtersButton.setSelected(show);
        rowsPanel.setVisible(show);
        setBorder(BorderFactory.createEmptyBorder(GAP, 6, show ? GAP : 0, 6));
        revalidate();
        repaint();
    }

    public void setOnFilterChanged(Runnable onFilterChanged) {
        this.onFilterChanged = onFilterChanged;
    }

    public void setRowCounts(int shown, int total) {
        countLabel.setText("Showing " + Text.count(shown) + " of " + Text.count(total));
    }

    private void addRow(FilterCondition initial) {
        FilterRow[] self = new FilterRow[1];
        FilterRow row = new FilterRow(columnNames, this::complete, this::fireChanged, () -> {
            addRow(new FilterCondition());
            fireChanged();
        }, () -> removeRow(self[0]));
        self[0] = row;
        row.applyCondition(initial);
        rows.add(row);
        rowsPanel.add(row);
        renumberRows();
        revalidate();
        repaint();
    }

    private void removeRow(FilterRow row) {
        if (rows.size() <= 1) {
            return;
        }
        rows.remove(row);
        rowsPanel.remove(row);
        renumberRows();
        revalidate();
        repaint();
        fireChanged();
    }

    private void renumberRows() {
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).setFirstRow(i == 0);
            rows.get(i).setRemoveEnabled(rows.size() > 1);
        }
    }

    public void clearAll() {
        searchField.setText("");
        rows.clear();
        rowsPanel.removeAll();
        addRow(new FilterCondition());
        fireChanged();
    }

    private void fireChanged() {
        if (loading) {
            return;
        }
        int active = activeConditions().size();
        filtersButton.setText(active == 0 ? FILTERS : FILTERS + " (" + active + ")");
        onFilterChanged.run();
    }

    private List<FilterCondition> activeConditions() {
        List<FilterCondition> active = new ArrayList<>();
        for (FilterRow row : rows) {
            FilterCondition condition = row.toCondition();
            if (condition.isEnabled() && hasValue(condition)) {
                active.add(condition);
            }
        }
        return active;
    }

    private static boolean hasValue(FilterCondition condition) {
        return condition.getValue() != null && !condition.getValue().isBlank();
    }

    static FilterCondition search(String text) {
        FilterCondition condition = new FilterCondition();
        condition.setColumn(FilterCondition.ALL_COLUMNS);
        condition.setOperator(FilterCondition.Operator.CONTAINS);
        condition.setValue(text.trim());
        return condition;
    }

    public RowFilter<Object, Object> buildRowFilter() {
        List<FilterCondition> active = activeConditions();
        ConditionMatcher search = searchField.getText().isBlank() ? null
                : new ConditionMatcher(search(searchField.getText()), columnNames);
        if (active.isEmpty() && search == null) {
            return null;
        }
        List<ConditionMatcher> matchers = active.stream()
                .map(condition -> new ConditionMatcher(condition, columnNames)).toList();
        return new RowFilter<>() {
            @Override
            public boolean include(Entry<?, ?> entry) {
                if (search != null && !search.matches(entry)) {
                    return false;
                }
                boolean result = true;
                for (int i = 0; i < matchers.size(); i++) {
                    boolean matches = matchers.get(i).matches(entry);
                    if (i == 0) {
                        result = matches;
                    } else if (active.get(i).getLogicOp() == FilterCondition.LogicOp.OR) {
                        result = result || matches;
                    } else {
                        result = result && matches;
                    }
                }
                return result;
            }
        };
    }

    private void saveCurrentFilter() {
        String name = JOptionPane.showInputDialog(this, "Filter name:", "Save Filter",
                JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) {
            return;
        }
        try {
            savedFilterDao.save(panelKey, name.trim(), toJson());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Failed to save filter: " + e.getMessage(),
                    "Save Filter", JOptionPane.ERROR_MESSAGE);
        }
    }

    String toJson() throws JsonProcessingException {
        return objectMapper.writeValueAsString(new Saved(searchField.getText().strip(),
                rows.stream().map(FilterRow::toCondition).toList()));
    }

    private void loadSavedFilter() {
        List<String> names = savedFilterDao.listNames(panelKey);
        if (names.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No saved filters yet.", "Load Filter",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JComboBox<String> combo = new JComboBox<>(names.toArray(new String[0]));
        ComboSizing.options(combo);
        int result = JOptionPane.showConfirmDialog(this, combo, "Load Filter",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        String selected = (String) combo.getSelectedItem();
        savedFilterDao.find(panelKey, selected).ifPresent(json -> {
            try {
                load(json);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Failed to load filter: " + e.getMessage(),
                        "Load Filter", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    void load(String json) throws JsonProcessingException {
        JsonNode tree = objectMapper.readTree(json);
        Saved saved = tree.isArray() ? new Saved("", List.of(objectMapper.treeToValue(tree, FilterCondition[].class)))
                : objectMapper.treeToValue(tree, Saved.class);
        loading = true;
        try {
            searchField.setText(saved.search());
            rows.clear();
            rowsPanel.removeAll();
            showRows(saved.conditions().stream().anyMatch(FilterBarPanel::hasValue));
            if (saved.conditions().isEmpty()) {
                addRow(new FilterCondition());
            } else {
                saved.conditions().forEach(this::addRow);
            }
        } finally {
            loading = false;
        }
        fireChanged();
    }
}
