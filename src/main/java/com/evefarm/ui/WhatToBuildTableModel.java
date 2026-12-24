package com.evefarm.ui;

import com.evefarm.model.BlueprintRow;
import com.evefarm.service.BuildRankingService.Ranked;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.Isk;
import com.evefarm.util.Text;

import java.util.List;
import java.util.Locale;

public final class WhatToBuildTableModel extends ColumnTableModel<Ranked> {

    private static final List<ColumnDef<Ranked>> COLUMNS = List.of(
            new ColumnDef<>("product", "Product", EveEntity.class,
                    r -> EveEntity.item(r.productName(), r.productId()),
                    "What the blueprint makes. Double-click to open it in the Calculator"),
            new ColumnDef<>("tech", "Tech", String.class, r -> r.techLevel().label(),
                    "T1, T2, T3, Faction, Storyline or Other, such as officer and deadspace items"),
            new ColumnDef<>("group", "Group", String.class, r -> r.choice().groupName(),
                    "The product's group, such as Frigate or Hybrid Charge"),
            new ColumnDef<>("category", "Category", String.class, false, r -> r.choice().categoryName(),
                    "The product's category, such as Ship or Module"),
            new ColumnDef<>("owner", "Owner", EveEntity.class, WhatToBuildTableModel::owner,
                    "Who has the blueprint: one of your characters or corporations. Empty when you don't have it"),
            new ColumnDef<>("blueprint", "Blueprint", String.class, WhatToBuildTableModel::kind,
                    "The blueprint the numbers count with: yours, or for one you don't have, an original "
                            + "researched to ME 10 and TE 20, a copy invented with the best decryptor, or a copy "
                            + "whose own price isn't counted"),
            new ColumnDef<>("me", "ME", Integer.class, Ranked::me,
                    "The blueprint's material efficiency"),
            new ColumnDef<>("te", "TE", Integer.class, Ranked::te,
                    "The blueprint's time efficiency"),
            new ColumnDef<>("makes", "Makes", String.class, r -> Text.count(r.units()),
                    "How many units one run makes"),
            new ColumnDef<>("cost", "Cost", Isk.class, r -> Isk.of(r.totalCost()),
                    "What one run costs: the materials, the job fees, the components and the invention, with "
                            + "the Calculator's settings"),
            new ColumnDef<>("profit", "Profit", Isk.class, r -> Isk.signed(r.profit()),
                    "What one run earns after the sales tax and broker fee of your selling character, less the "
                            + "cost"),
            new ColumnDef<>("allRunsProfit", "All Runs Profit", Isk.class, WhatToBuildTableModel::allRunsProfit,
                    "For a copy you have: the profit of all the runs it has left"),
            new ColumnDef<>("margin", "Margin", String.class, r -> margin(r.margin()),
                    "The profit as a share of the cost"),
            new ColumnDef<>("iskPerHour", "ISK/h", Isk.class, r -> Isk.signed(r.iskPerHour()),
                    "The profit per hour of the job, the components' time included"),
            new ColumnDef<>("time", "Time", String.class, r -> PlanTableModel.formatDuration(r.time()),
                    "How long one run takes, the components' time included"),
            new ColumnDef<>("soldPerDay", "Sold per Day", String.class,
                    r -> TradeHubTableModel.perDay(r.soldPerDay()),
                    "About how many are bought from sell orders each day in The Forge, over the last 30 days. "
                            + "Read for the most profitable ones shown"),
            new ColumnDef<>("skills", "Skills", String.class, r -> r.canBuild() ? "" : "Missing",
                    "Missing when the Calculator's character lacks a skill needed to build it"),
            new ColumnDef<>("productId", "Product ID", Integer.class, false, Ranked::productId,
                    "EVE's ID of the product")
    );

    public WhatToBuildTableModel() {
        super(COLUMNS);
    }

    private static EveEntity owner(Ranked ranked) {
        BlueprintRow owned = ranked.owned();
        return owned == null ? EveEntity.NONE
                : EveEntity.owner(owned.ownerName(), owned.ownerId(), owned.corporation());
    }

    static String kind(Ranked ranked) {
        return switch (ranked.source()) {
            case OWNED -> kind(ranked.owned());
            case INVENTED -> "Invented";
            case RESEARCHED -> "Researched original";
            case COPY -> "Copy, price not counted";
        };
    }

    static String kind(BlueprintRow blueprint) {
        if (!blueprint.copy()) {
            return "Original";
        }
        return blueprint.runs() == 1 ? "Copy, 1 run" : "Copy, " + Text.count(blueprint.runs()) + " runs";
    }

    private static Isk allRunsProfit(Ranked ranked) {
        return ranked.owned() != null && ranked.owned().copy()
                ? Isk.signed(ranked.profit() * ranked.owned().runs()) : Isk.NONE;
    }

    static String margin(Double margin) {
        return margin == null ? "" : String.format(Locale.US, "%.1f%%", margin * 100);
    }
}
