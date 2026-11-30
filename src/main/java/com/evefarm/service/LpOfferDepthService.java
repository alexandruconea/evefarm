package com.evefarm.service;

import com.evefarm.esi.EsiException;
import com.evefarm.esi.MarketsApi;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.dto.MarketOrderDto;
import com.evefarm.model.LpOfferRow;
import com.evefarm.model.LpRequiredItem;
import com.evefarm.model.SellingFees;
import com.evefarm.model.TradeHub;
import com.evefarm.service.HubMarket.Fill;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class LpOfferDepthService {

    private static final int PARALLEL_REQUESTS = 8;

    public record JitaOrders(Map<Integer, List<MarketOrderDto>> byType, Map<Long, Integer> jumpsToJita,
                             Instant readAt) {
    }

    public record Purchase(LpRequiredItem item, boolean buildMaterial, long needed, long forSale, Double lowestPrice,
                           long bought, double cost) {

        public boolean enough() {
            return bought >= needed;
        }

        public Double averagePrice() {
            return bought > 0 ? cost / bought : null;
        }

        public Double aboveLowest() {
            return lowestPrice == null ? null : cost - lowestPrice * bought;
        }
    }

    public record Sale(long units, long sold, Double unitPrice, Double profit, Double iskPerLp, Double netProfit,
                       Double netIskPerLp) {

        public boolean enough() {
            return sold >= units;
        }
    }

    public record Result(long lp, double isk, List<Purchase> purchases, Double otherCost, Sale sellOrder,
                         Sale buyOrders) {
    }

    private final MarketsApi marketsApi;
    private final JumpCounter jumpCounter;

    public LpOfferDepthService(MarketsApi marketsApi, UniverseApi universeApi) {
        this.marketsApi = marketsApi;
        this.jumpCounter = new JumpCounter(universeApi);
    }

    public JitaOrders read(LpOfferRow offer) {
        Map<Integer, String> orderTypes = new LinkedHashMap<>();
        for (LpRequiredItem item : items(offer)) {
            orderTypes.put(item.typeId(), "sell");
        }
        orderTypes.put(offer.outputTypeId(), "all");
        Map<Integer, Future<List<MarketOrderDto>>> pending = new LinkedHashMap<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_REQUESTS)) {
            orderTypes.forEach((typeId, orderType) -> pending.put(typeId,
                    executor.submit(() -> fetch(typeId, orderType))));
        }
        Map<Integer, List<MarketOrderDto>> byType = new HashMap<>();
        pending.forEach((typeId, future) -> {
            if (future.state() == Future.State.FAILED && future.exceptionNow() instanceof RuntimeException e) {
                throw e;
            }
            byType.put(typeId, future.resultNow());
        });
        return new JitaOrders(byType, jumpsToJita(byType.getOrDefault(offer.outputTypeId(), List.of())),
                Instant.now());
    }

    private Map<Long, Integer> jumpsToJita(List<MarketOrderDto> output) {
        return jumpCounter.toSystem(HubMarket.systemsToMeasure(output, TradeHub.JITA), TradeHub.JITA.systemId(),
                "its buy orders are left out");
    }

    private List<MarketOrderDto> fetch(int typeId, String orderType) {
        try {
            return marketsApi.listRegionOrders(TradeHub.JITA.regionId(), typeId, orderType);
        } catch (EsiException e) {
            if (e.statusCode() == 400 || e.statusCode() == 404 || e.statusCode() == 422) {
                return List.of();
            }
            throw e;
        }
    }

    public static Result price(LpOfferRow offer, int times, JitaOrders orders, SellingFees fees) {
        List<Purchase> purchases = new ArrayList<>();
        Map<Integer, Long> taken = new HashMap<>();
        offer.requiredItems().forEach(item -> purchases.add(purchase(item, false, times, orders, taken)));
        offer.buildMaterials().forEach(item -> purchases.add(purchase(item, true, times, orders, taken)));
        Double otherCost = purchases.stream().allMatch(Purchase::enough)
                ? purchases.stream().mapToDouble(Purchase::cost).sum() : null;

        long lp = offer.lpCost() * times;
        double isk = offer.iskCost() * times;
        long units = offer.outputUnits() * times;
        List<MarketOrderDto> output = orders.byType().getOrDefault(offer.outputTypeId(), List.of());
        List<MarketOrderDto> sellOrders = sellOrders(output);
        Double lowestSell = sellOrders.isEmpty() ? null : sellOrders.getFirst().price();
        Sale sellOrder = sale(units, units, lowestSell, lp, isk, otherCost, fees.salesTax(), fees.brokerFee());
        Fill bought = HubMarket.fill(HubMarket.buyOrders(output, TradeHub.JITA, orders.jumpsToJita()), units);
        Sale buyOrders = sale(units, bought.units(), bought.units() > 0 ? bought.isk() / bought.units() : null, lp,
                isk, otherCost, fees.salesTax(), 0);
        return new Result(lp, isk, purchases, otherCost, sellOrder, buyOrders);
    }

    private static List<LpRequiredItem> items(LpOfferRow offer) {
        List<LpRequiredItem> items = new ArrayList<>(offer.requiredItems());
        items.addAll(offer.buildMaterials());
        return items;
    }

    private static Purchase purchase(LpRequiredItem item, boolean buildMaterial, int times, JitaOrders orders,
                                     Map<Integer, Long> taken) {
        List<MarketOrderDto> forSale = sellOrders(orders.byType().getOrDefault(item.typeId(), List.of()));
        long needed = item.quantity() * times;
        long before = taken.getOrDefault(item.typeId(), 0L);
        Fill earlier = HubMarket.fill(forSale, before);
        Fill upTo = HubMarket.fill(forSale, before + needed);
        taken.put(item.typeId(), before + needed);
        return new Purchase(item, buildMaterial, needed, forSale.stream().mapToLong(MarketOrderDto::volumeRemain).sum(),
                forSale.isEmpty() ? null : forSale.getFirst().price(), upTo.units() - earlier.units(),
                upTo.isk() - earlier.isk());
    }

    private static Sale sale(long units, long sold, Double unitPrice, long lp, double isk, Double otherCost,
                             double salesTax, double brokerFee) {
        if (unitPrice == null || otherCost == null || sold < units) {
            return new Sale(units, sold, unitPrice, null, null, null, null);
        }
        double profit = units * unitPrice - isk - otherCost;
        double netProfit = IndustryCalculator.sell(units, unitPrice, salesTax, brokerFee).net() - isk - otherCost;
        return new Sale(units, sold, unitPrice, profit, perLp(profit, lp), netProfit, perLp(netProfit, lp));
    }

    private static Double perLp(double profit, long lp) {
        return lp > 0 ? profit / lp : null;
    }

    private static List<MarketOrderDto> sellOrders(List<MarketOrderDto> orders) {
        return HubMarket.sellOrders(orders, TradeHub.JITA);
    }
}
