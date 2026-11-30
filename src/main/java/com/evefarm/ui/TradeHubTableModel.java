package com.evefarm.ui;

import com.evefarm.model.TradeHub;
import com.evefarm.service.TradeHubService.Best;
import com.evefarm.service.TradeHubService.Row;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.ui.column.Isk;
import com.evefarm.util.IskFormatter;
import com.evefarm.util.Text;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class TradeHubTableModel extends ColumnTableModel<Row> {

    private static final List<ColumnDef<Row>> COLUMNS = List.of(
            new ColumnDef<>("market", "Market", String.class, r -> r.hub().label(),
                    "The trade hub: its main station, where most of the trading happens"),
            new ColumnDef<>("jumps", "Jumps", String.class, r -> r.jumps() == null ? "" : Text.count(r.jumps()),
                    "Jumps from the system you build in, by the shortest route"),
            new ColumnDef<>("sellOrder", "Sell Order", Isk.class, r -> Isk.of(r.lowestSell()),
                    "The lowest sell order in the hub's station"),
            new ColumnDef<>("listed", "Listed", String.class, r -> r.failure() == null ? Text.count(r.listed()) : "",
                    "How many are already listed for sale in the hub's station"),
            new ColumnDef<>("buyOrder", "Buy Order", Isk.class, r -> Isk.of(r.highestBuy()),
                    "The highest buy order you can sell to in the hub's station"),
            new ColumnDef<>("sellableNow", "Sellable Now", String.class,
                    r -> r.failure() == null ? Text.count(r.sellableNow()) : "",
                    "How many you can sell to the hub's buy orders right away for no less than 90% of the "
                            + "highest one. Buy orders far below it, such as lowballs at a few ISK, don't count"),
            new ColumnDef<>("soldPerDay", "Sold per Day", String.class, r -> perDay(r.soldPerDay()),
                    "About how many are bought from sell orders each day in the hub's region, over the last "
                            + "30 days"),
            new ColumnDef<>("sellOrderProfit", "Sell Order Profit", Isk.class, r -> Isk.signed(r.sellOrderProfit()),
                    "Listing them all at the lowest sell order: what you get after the broker fee and the sales "
                            + "tax, less the total cost"),
            new ColumnDef<>("buyOrderProfit", "Buy Order Profit", Isk.class, r -> Isk.signed(r.buyOrderProfit()),
                    "Selling them all to the hub's buy orders right away, the best price first: what you get "
                            + "after the sales tax, less the total cost. Empty when the buy orders can't take "
                            + "them all")
    );

    public TradeHubTableModel() {
        super(COLUMNS);
    }

    static String perDay(Double perDay) {
        if (perDay == null) {
            return "";
        }
        if (perDay >= 10) {
            return String.format(Locale.US, "%,.0f", perDay);
        }
        String text = String.format(Locale.US, "%.1f", perDay);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    static String advice(List<Row> rows, Optional<Best> best, long units, String product) {
        List<String> failed = rows.stream().filter(row -> row.failure() != null).map(row -> row.hub().label())
                .toList();
        if (failed.size() == rows.size()) {
            return "Couldn't read the markets of the trade hubs - see the log.";
        }
        StringBuilder text = new StringBuilder();
        if (best.isEmpty()) {
            text.append("None of the trade hubs has a price for ").append(product).append('.');
        } else {
            Best chosen = best.get();
            text.append("Best: ").append(chosen.row().hub().label())
                    .append(chosen.sellOrder() ? ", with a sell order: " : ", selling to buy orders: ")
                    .append(IskFormatter.format(chosen.profit())).append(" profit");
            rows.stream().filter(row -> row.hub() == TradeHub.JITA && row != chosen.row())
                    .map(Row::bestProfit).filter(profit -> profit != null && profit < chosen.profit()).findFirst()
                    .ifPresent(jita -> text.append(", ").append(IskFormatter.format(chosen.profit() - jita))
                            .append(" more than in Jita"));
            text.append('.');
            Double perDay = chosen.row().soldPerDay();
            if (chosen.sellOrder() && perDay != null) {
                if (perDay <= 0) {
                    text.append(" None sold there in the last 30 days.");
                } else if (perDay < units) {
                    text.append(" About ").append(perDay(perDay)).append(" sell there a day, fewer than the ")
                            .append(Text.count(units)).append(" you build.");
                } else {
                    text.append(" About ").append(perDay(perDay)).append(" sell there a day.");
                }
            }
            if (chosen.profit() < 0) {
                text.append(" It loses ISK in every hub.");
            }
        }
        if (!failed.isEmpty()) {
            text.append(" Couldn't read ").append(String.join(", ", failed)).append(" - see the log.");
        }
        return text.toString();
    }
}
