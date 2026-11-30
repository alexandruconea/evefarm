package com.evefarm.service;

import com.evefarm.esi.EsiException;
import com.evefarm.esi.MarketsApi;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.dto.MarketOrderDto;
import com.evefarm.model.SellingFees;
import com.evefarm.model.TradeHub;
import com.evefarm.service.TradeHubService.Best;
import com.evefarm.service.TradeHubService.Market;
import com.evefarm.service.TradeHubService.Row;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TradeHubServiceTest {

    private static final int HECATE = 35683;
    private static final long AMARR_OTHER_STATION = 60_008_000L;
    private static final long RANNI = 30_002_400L;
    private static final SellingFees FEES = new SellingFees("Varlax", 0.05, 0.01);

    @Test
    void eachHubCountsOnlyTheOrdersOfItsOwnStation() {
        Market amarr = market(TradeHub.AMARR, List.of(
                sell(1, 1_000_000, 10, TradeHub.AMARR.stationId()),
                sell(2, 900_000, 10, AMARR_OTHER_STATION),
                buy(3, 900_000, 5, TradeHub.AMARR.stationId(), "station"),
                buy(4, 950_000, 5, AMARR_OTHER_STATION, "station")));

        Row row = TradeHubService.row(amarr, 2, 1_500_000, FEES);

        assertEquals(1_000_000, row.lowestSell(), 1e-9);
        assertEquals(10, row.listed());
        assertEquals(900_000, row.highestBuy(), 1e-9);
        assertEquals(5, row.sellableNow());
        assertEquals(2_000_000 - 100_000 - 20_000 - 1_500_000, row.sellOrderProfit(), 1e-6);
        assertEquals(1_800_000 * 0.95 - 1_500_000, row.buyOrderProfit(), 1e-6);
    }

    @Test
    void buyOrdersThatCantTakeEverythingLeaveNoBuyOrderProfit() {
        Market jita = market(TradeHub.JITA, List.of(buy(1, 900_000, 5, TradeHub.JITA.stationId(), "station")));

        Row row = TradeHubService.row(jita, 10, 1_500_000, FEES);

        assertEquals(5, row.sellableNow());
        assertNull(row.buyOrderProfit());
        assertNull(row.sellOrderProfit());
    }

    @Test
    void onlyBuyOrdersNearTheTopCountAsSellableNowNotTheLowballs() {
        long jita44 = TradeHub.JITA.stationId();
        Market jita = market(TradeHub.JITA, List.of(
                buy(1, 60_600_000, 7, jita44, "station"),
                buy(2, 60_000_000, 1, jita44, "station"),
                buy(3, 55_120_000, 1, jita44, "region"),
                buy(4, 45_160_000, 10, jita44, "station"),
                buy(5, 223_200, 49, jita44, "40"),
                buy(6, 0.03, 1_000_000, jita44, "40")));

        Row row = TradeHubService.row(jita, 2, 50_000_000, FEES);

        assertEquals(9, row.sellableNow());
        assertEquals(2 * 60_600_000 * 0.95 - 50_000_000, row.buyOrderProfit(), 1e-6);
    }

    @Test
    void aHubWhoseMarketCouldntBeReadHasNoNumbers() {
        Row row = TradeHubService.row(Market.failed(TradeHub.HEK, "timed out"), 2, 1_500_000, FEES);

        assertEquals("timed out", row.failure());
        assertNull(row.lowestSell());
        assertNull(row.sellOrderProfit());
        assertNull(row.buyOrderProfit());
    }

    @Test
    void theBestIsTheHighestProfitOfAnyHubEitherWayOfSelling() {
        Row jita = row(TradeHub.JITA, 300_000.0, 100_000.0);
        Row hek = row(TradeHub.HEK, 250_000.0, 350_000.0);
        Row rens = row(TradeHub.RENS, null, null);

        Best best = TradeHubService.best(List.of(jita, hek, rens)).orElseThrow();

        assertSame(hek, best.row());
        assertFalse(best.sellOrder());
        assertEquals(350_000, best.profit(), 1e-9);
        assertTrue(TradeHubService.best(List.of(rens)).isEmpty());
    }

    @Test
    void theMarketsAreReadOnceEveryFiveMinutesWithTheJumpsFromTheBuildSystem() {
        MarketsApi markets = mock(MarketsApi.class);
        MarketHistoryService history = mock(MarketHistoryService.class);
        UniverseApi universe = mock(UniverseApi.class);
        when(markets.listRegionOrders(anyLong(), eq(HECATE))).thenReturn(List.of());
        when(markets.listRegionOrders(TradeHub.AMARR.regionId(), HECATE))
                .thenReturn(List.of(sell(1, 1_000_000, 3, TradeHub.AMARR.stationId())));
        when(history.dailyVolumes(anyLong(), anyList())).thenReturn(Map.of(HECATE, 6.0));
        when(universe.jumps(anyLong(), anyLong())).thenReturn(OptionalInt.of(9));
        MovingClock clock = new MovingClock();
        TradeHubService service = new TradeHubService(markets, history, new JumpCounter(universe), clock);

        List<Market> first = service.markets(HECATE, RANNI);
        service.markets(HECATE, RANNI);
        clock.now = clock.now.plus(Duration.ofMinutes(6));
        service.markets(HECATE, RANNI);

        assertEquals(List.of(TradeHub.values()), first.stream().map(Market::hub).toList());
        assertEquals(1, first.get(1).orders().size());
        assertEquals(9, first.get(1).jumps());
        assertEquals(6.0, first.get(1).soldPerDay(), 1e-9);
        verify(markets, times(2)).listRegionOrders(TradeHub.AMARR.regionId(), HECATE);
        verify(universe, times(1)).jumps(RANNI, TradeHub.AMARR.systemId());
    }

    @Test
    void aHubEsiCantReadIsMarkedWhileTheOthersAreShown() {
        MarketsApi markets = mock(MarketsApi.class);
        MarketHistoryService history = mock(MarketHistoryService.class);
        when(markets.listRegionOrders(anyLong(), anyInt())).thenReturn(List.of());
        when(markets.listRegionOrders(TradeHub.RENS.regionId(), HECATE))
                .thenThrow(new EsiException(504, "Timeout contacting tranquility"));
        when(markets.listRegionOrders(TradeHub.DODIXIE.regionId(), HECATE))
                .thenThrow(new EsiException(404, "Type not found"));
        when(history.dailyVolumes(anyLong(), anyList())).thenReturn(Map.of());
        TradeHubService service = new TradeHubService(markets, history, new JumpCounter(mock(UniverseApi.class)),
                new MovingClock());

        List<Market> read = service.markets(HECATE, null);

        assertTrue(read.get(4).failure().contains("504"));
        assertNull(read.get(2).failure(), "a type ESI doesn't know just has no orders");
        assertNull(read.get(0).failure());
        assertNull(read.get(0).jumps());
        assertNull(read.get(0).soldPerDay());
    }

    static Row row(TradeHub hub, Double sellOrderProfit, Double buyOrderProfit) {
        return new Row(hub, null, null, 0, null, 0, null, sellOrderProfit, buyOrderProfit, null);
    }

    private static Market market(TradeHub hub, List<MarketOrderDto> orders) {
        return new Market(hub, orders, Map.of(), null, null, null);
    }

    private static MarketOrderDto sell(long orderId, double price, long units, long location) {
        return new MarketOrderDto(orderId, HECATE, units, units, price, false, null, null, location, null, 90,
                "region", null, null, null, false, null);
    }

    private static MarketOrderDto buy(long orderId, double price, long units, long location, String range) {
        return new MarketOrderDto(orderId, HECATE, units, units, price, true, null, null, location, null, 90, range,
                null, null, null, false, null);
    }

    private static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-11-30T12:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
