package com.evefarm.service;

import com.evefarm.esi.dto.MarketOrderDto;
import com.evefarm.model.TradeHub;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class HubMarket {

    public record Fill(long units, double isk) {
    }

    public static List<MarketOrderDto> sellOrders(List<MarketOrderDto> orders, TradeHub hub) {
        return orders.stream()
                .filter(order -> !order.isBuyOrder() && order.locationId() == hub.stationId())
                .sorted(Comparator.comparingDouble(MarketOrderDto::price))
                .toList();
    }

    public static List<MarketOrderDto> buyOrders(List<MarketOrderDto> orders, TradeHub hub,
                                                 Map<Long, Integer> jumpsToHub) {
        return orders.stream()
                .filter(order -> order.isBuyOrder() && reaches(order, hub, jumpsToHub))
                .sorted(Comparator.comparingDouble(MarketOrderDto::price).reversed())
                .toList();
    }

    public static Set<Long> systemsToMeasure(List<MarketOrderDto> orders, TradeHub hub) {
        return orders.stream()
                .filter(order -> order.isBuyOrder() && order.systemId() != null && order.systemId() != hub.systemId()
                        && jumpRange(order.range()) != null && jumpRange(order.range()) > 0)
                .map(MarketOrderDto::systemId)
                .collect(Collectors.toSet());
    }

    static boolean reaches(MarketOrderDto buyOrder, TradeHub hub, Map<Long, Integer> jumpsToHub) {
        if (buyOrder.locationId() == hub.stationId() || "region".equals(buyOrder.range())) {
            return true;
        }
        Integer reach = jumpRange(buyOrder.range());
        Integer jumps = buyOrder.systemId() == null ? null
                : buyOrder.systemId() == hub.systemId() ? Integer.valueOf(0) : jumpsToHub.get(buyOrder.systemId());
        return reach != null && jumps != null && jumps <= reach;
    }

    static Integer jumpRange(String range) {
        if ("solarsystem".equals(range)) {
            return 0;
        }
        try {
            return Integer.valueOf(range);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Fill fill(List<MarketOrderDto> bestFirst, long units) {
        long left = units;
        double isk = 0;
        for (MarketOrderDto order : bestFirst) {
            if (left <= 0) {
                break;
            }
            long take = Math.min(left, order.volumeRemain());
            long minimum = order.minVolume() == null ? 1 : Math.min(order.minVolume(), order.volumeRemain());
            if (take < minimum) {
                continue;
            }
            isk += take * order.price();
            left -= take;
        }
        return new Fill(units - left, isk);
    }

    private HubMarket() {
    }
}
