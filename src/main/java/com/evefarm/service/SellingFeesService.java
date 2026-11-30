package com.evefarm.service;

import com.evefarm.model.CharacterRole;
import com.evefarm.model.LpNetValues;
import com.evefarm.model.LpOfferRow;
import com.evefarm.model.OwnedSkill;
import com.evefarm.model.SellingFees;
import com.evefarm.model.StandingRow;
import com.evefarm.model.TradeHub;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;

public final class SellingFeesService {

    static final int ASSUMED_LEVEL = 4;

    private record Seller(String name, IntUnaryOperator level, Map<Long, Double> standings) {
    }

    private final CharacterService characterService;
    private final SkillService skillService;
    private final StandingService standingService;

    public SellingFeesService(CharacterService characterService, SkillService skillService,
                              StandingService standingService) {
        this.characterService = characterService;
        this.skillService = skillService;
        this.standingService = standingService;
    }

    public SellingFees sellerFees() {
        return fees(seller(), TradeHub.JITA);
    }

    public Map<TradeHub, SellingFees> sellerHubFees() {
        Seller seller = seller();
        Map<TradeHub, SellingFees> fees = new EnumMap<>(TradeHub.class);
        for (TradeHub hub : TradeHub.values()) {
            fees.put(hub, fees(seller, hub));
        }
        return fees;
    }

    public Optional<SellingFees> chosenSellerFees() {
        return characterService.roleCharacterId(CharacterRole.SELLING)
                .flatMap(id -> characterService.listCharacters().stream()
                        .filter(character -> character.characterId() == id).findFirst())
                .map(seller -> characterFees(seller.characterId(), seller.characterName()));
    }

    public SellingFees characterFees(long characterId, String characterName) {
        return fees(seller(characterId, characterName), TradeHub.JITA);
    }

    private Seller seller() {
        return characterService.characterFor(CharacterRole.SELLING)
                .map(character -> seller(character.characterId(), character.characterName()))
                .orElseGet(() -> new Seller(null, skillId -> ASSUMED_LEVEL, Map.of()));
    }

    private Seller seller(long characterId, String characterName) {
        Map<Integer, Integer> levels = skillService.skills(characterId)
                .map(skills -> skills.skills().stream()
                        .collect(Collectors.toMap(OwnedSkill::skillId, OwnedSkill::activeLevel, (a, b) -> a)))
                .orElse(null);
        Map<Long, Double> standings = standingService.getRows().stream()
                .filter(row -> row.characterId() == characterId)
                .collect(Collectors.toMap(StandingRow::fromId, StandingRow::standing, (a, b) -> a));
        return new Seller(characterName,
                skillId -> levels == null ? ASSUMED_LEVEL : levels.getOrDefault(skillId, 0), standings);
    }

    private static SellingFees fees(Seller seller, TradeHub hub) {
        return fees(seller.name(), seller.level(), seller.standings(), hub);
    }

    static SellingFees fees(String characterName, IntUnaryOperator level, Map<Long, Double> standings,
                            TradeHub hub) {
        return new SellingFees(characterName, IndustryCalculator.salesTax(level),
                IndustryCalculator.brokerFee(level, standings.getOrDefault(hub.factionId(), 0.0),
                        standings.getOrDefault(hub.corporationId(), 0.0)));
    }

    public static LpOfferRow afterFees(LpOfferRow row, SellingFees fees) {
        Double profitSell = netProfit(row, row.sellPricePerUnit(), fees.salesTax(), fees.brokerFee());
        Double profitBuy = netProfit(row, row.buyPricePerUnit(), fees.salesTax(), 0);
        return row.withNet(new LpNetValues(perLp(row, profitSell), perLp(row, profitBuy), profitSell, profitBuy));
    }

    private static Double netProfit(LpOfferRow row, Double unitPrice, double salesTax, double brokerFee) {
        Double otherCost = row.otherCost();
        if (unitPrice == null || otherCost == null) {
            return null;
        }
        return IndustryCalculator.sell(row.outputUnits(), unitPrice, salesTax, brokerFee).net() - row.iskCost()
                - otherCost;
    }

    private static Double perLp(LpOfferRow row, Double profit) {
        return profit == null || row.lpCost() <= 0 ? null : profit / row.lpCost();
    }
}
