package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ContractContentsDialogTest {

    private static JPanel items(String title) {
        JScrollPane scroll = new JScrollPane(new JTable(3, 6));
        scroll.setPreferredSize(new Dimension(760, 200));
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(new JLabel(title), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    @Test
    void theItemsAskedForInReturnStartWhereTheItemsOfTheContractDo() {
        JPanel included = items("Items in this contract");
        included.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel column = ContractContentsDialog.column(included, items("Items asked for in return"), new JLabel(" "));
        column.setSize(column.getPreferredSize());
        column.doLayout();

        assertEquals(760, column.getWidth());
        assertArrayEquals(new int[]{0, 0, 0},
                Arrays.stream(column.getComponents()).mapToInt(Component::getX).toArray());
    }
}
