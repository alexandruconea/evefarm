package com.evefarm.model;

public record OfficerDrop(long id, int typeId, String typeName, int quantity, double unitPrice) {

    public double totalValue() {
        return quantity * unitPrice;
    }
}
