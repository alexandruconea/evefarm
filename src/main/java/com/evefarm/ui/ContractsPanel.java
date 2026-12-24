package com.evefarm.ui;

import com.evefarm.AppContext;
import com.evefarm.model.ContractRow;
import com.evefarm.service.CorporationService;

import javax.swing.SwingUtilities;
import javax.swing.table.TableColumn;
import java.awt.Point;

public final class ContractsPanel extends DataTablePanel<ContractRow> {

    private final AppContext appContext;
    private final ContractsTableModel tableModel;

    public ContractsPanel(AppContext appContext) {
        this(appContext, new ContractsTableModel());
    }

    private ContractsPanel(AppContext appContext, ContractsTableModel tableModel) {
        super(appContext, "contracts", tableModel, "contracts",
                "No contracts yet.\nRun Update > Contracts to read them from EVE.", () -> CorporationService.merged(
                        appContext.contractService.getContractRows(), appContext.corporationService.contractRows(),
                        ContractRow::contractId));
        this.appContext = appContext;
        this.tableModel = tableModel;
        showInfoColumn();
        Clicks.onLinks(table, point -> isOnInfo(point) ? contractAt(point) : null,
                contract -> "Show what's in this contract", this::open);
        Clicks.twice(table, point -> isOnInfo(point) ? null : contractAt(point), this::open);
    }

    private void showInfoColumn() {
        int infoModelIndex = infoModelIndex();
        for (int i = 0; i < table.getColumnCount(); i++) {
            if (table.convertColumnIndexToModel(i) == infoModelIndex) {
                return;
            }
        }
        TableColumn column = new TableColumn(infoModelIndex);
        column.setIdentifier(ContractsTableModel.INFO_COLUMN);
        column.setHeaderValue(tableModel.getColumnName(infoModelIndex));
        table.addColumn(column);
        table.moveColumn(table.getColumnCount() - 1, 0);
    }

    private int infoModelIndex() {
        for (int i = 0; i < tableModel.columns().size(); i++) {
            if (ContractsTableModel.INFO_COLUMN.equals(tableModel.columns().get(i).key())) {
                return i;
            }
        }
        return -1;
    }

    private boolean isOnInfo(Point point) {
        int viewColumn = table.columnAtPoint(point);
        return viewColumn >= 0 && table.convertColumnIndexToModel(viewColumn) == infoModelIndex();
    }

    private ContractRow contractAt(Point point) {
        return tableModel.shownAt(table, table.rowAtPoint(point));
    }

    private void open(ContractRow contract) {
        new ContractContentsDialog(SwingUtilities.getWindowAncestor(this), appContext, contract).setVisible(true);
    }
}
