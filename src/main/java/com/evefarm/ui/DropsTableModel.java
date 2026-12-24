package com.evefarm.ui;

import com.evefarm.model.OfficerDrop;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.Count;
import com.evefarm.ui.column.Isk;

import java.util.List;

public final class DropsTableModel extends ColumnTableModel<OfficerDrop> {

    private static final List<ColumnDef<OfficerDrop>> COLUMNS = List.of(
            new ColumnDef<>("item", "Item", EveEntity.class, r -> EveEntity.item(r.typeName(), r.typeId()),
                    "The item the officer dropped"),
            new ColumnDef<>("quantity", "Qty", Count.class, r -> new Count(r.quantity()),
                    "How many dropped"),
            new ColumnDef<>("unitPrice", "Unit Price", Isk.class, r -> Isk.of(r.unitPrice()),
                    "The price of one unit: the market price, or the price you typed"),
            new ColumnDef<>("total", "Value", Isk.class, r -> Isk.of(r.totalValue()),
                    "The unit price times the quantity")
    );

    public DropsTableModel() {
        super(COLUMNS);
    }
}
