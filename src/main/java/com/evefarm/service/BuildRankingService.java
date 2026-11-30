package com.evefarm.service;

import com.evefarm.model.BlueprintChoice;
import com.evefarm.model.BlueprintRow;
import com.evefarm.model.IndustryActivity;
import com.evefarm.model.TechLevel;
import com.evefarm.model.TypeQuantity;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class BuildRankingService {

    private static final Logger LOG = Logger.getLogger(BuildRankingService.class.getName());
    static final int RESEARCHED_ME = 10;
    static final int RESEARCHED_TE = 20;

    public enum Source {
        OWNED, INVENTED, RESEARCHED, COPY
    }

    public record Ranked(BlueprintChoice choice, BlueprintRow owned, Source source, int me, int te, int productId,
                         String productName, long units, double totalCost, double profit, double iskPerHour,
                         Duration time, boolean canBuild, Double soldPerDay) {

        public TechLevel techLevel() {
            return choice.techLevel();
        }

        public Double margin() {
            return totalCost > 0 ? profit / totalCost : null;
        }

        public Ranked withSoldPerDay(Double perDay) {
            return new Ranked(choice, owned, source, me, te, productId, productName, units, totalCost, profit,
                    iskPerHour, time, canBuild, perDay);
        }
    }

    public interface Progress {
        void update(int done, int total);
    }

    private record Plan(IndustryService.Settings settings, Source source) {
    }

    private final IndustryService industryService;
    private final IndustryCatalogService industryCatalogService;
    private final BlueprintService blueprintService;
    private final CorporationService corporationService;
    private final MarketHistoryService marketHistoryService;
    private final PriceService priceService;

    public BuildRankingService(IndustryService industryService, IndustryCatalogService industryCatalogService,
                               BlueprintService blueprintService, CorporationService corporationService,
                               MarketHistoryService marketHistoryService, PriceService priceService) {
        this.industryService = industryService;
        this.industryCatalogService = industryCatalogService;
        this.blueprintService = blueprintService;
        this.corporationService = corporationService;
        this.marketHistoryService = marketHistoryService;
        this.priceService = priceService;
    }

    public List<Ranked> rank(IndustryService.Settings settings, boolean everything, Progress progress) {
        industryCatalogService.refreshIfStale();
        List<BlueprintChoice> choices = industryCatalogService.manufacturingChoices();
        List<BlueprintRow> ownedRows = new ArrayList<>(blueprintService.getBlueprintRows());
        ownedRows.addAll(corporationService.blueprintRows());
        Map<Integer, BlueprintRow> owned = bestOfEachType(ownedRows, choices.stream()
                .map(BlueprintChoice::blueprintId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(BlueprintRow::typeId, Function.identity()));
        List<BlueprintChoice> candidates = everything ? choices
                : choices.stream().filter(choice -> owned.containsKey(choice.blueprintId())).toList();
        priceService.ensureFreshPrices(typesMade(candidates));
        List<Ranked> ranked = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            BlueprintChoice choice = candidates.get(i);
            BlueprintRow blueprint = owned.get(choice.blueprintId());
            Plan plan = plan(settings, choice, blueprint);
            try {
                ranked.add(ranked(choice, blueprint, plan, industryService.calculate(plan.settings())));
            } catch (RuntimeException e) {
                LOG.warning("Couldn't work out " + choice.productName() + ": " + e.getMessage());
            }
            progress.update(i + 1, candidates.size());
        }
        return ordered(ranked);
    }

    public Map<Integer, Double> soldPerDay(Collection<Integer> productIds) {
        return marketHistoryService.dailyVolumes(productIds);
    }

    private Plan plan(IndustryService.Settings settings, BlueprintChoice choice, BlueprintRow owned) {
        int blueprint = choice.blueprintId();
        if (owned != null) {
            return new Plan(settings.forBlueprint(blueprint, owned.materialEfficiency(), owned.timeEfficiency(),
                    false), Source.OWNED);
        }
        if (!industryCatalogService.inventionSources(blueprint).isEmpty()) {
            return new Plan(settings.forBlueprint(blueprint, 0, 0, true), Source.INVENTED);
        }
        if (choice.techLevel() == TechLevel.TECH_I) {
            return new Plan(settings.forBlueprint(blueprint, RESEARCHED_ME, RESEARCHED_TE, false),
                    Source.RESEARCHED);
        }
        return new Plan(settings.forBlueprint(blueprint, 0, 0, false), Source.COPY);
    }

    private Set<Integer> typesMade(List<BlueprintChoice> choices) {
        Set<Integer> types = new HashSet<>();
        for (BlueprintChoice choice : choices) {
            industryCatalogService.activity(choice.blueprintId(), IndustryActivity.MANUFACTURING)
                    .ifPresent(activity -> {
                        if (activity.product() != null) {
                            types.add(activity.product().typeId());
                        }
                        activity.materials().stream().map(TypeQuantity::typeId).forEach(types::add);
                    });
        }
        return types;
    }

    static List<BlueprintRow> bestOfEachType(Collection<BlueprintRow> owned, Set<Integer> manufacturable) {
        List<BlueprintRow> rows = List.copyOf(owned);
        return rows.stream().map(BlueprintRow::typeId).distinct().filter(manufacturable::contains)
                .map(type -> BlueprintService.best(type, rows))
                .flatMap(Optional::stream)
                .toList();
    }

    private static Ranked ranked(BlueprintChoice choice, BlueprintRow owned, Plan plan,
                                 IndustryService.Result result) {
        IndustryService.Option option = result.options().get(result.bestIndex());
        int me = option.invention() != null ? option.invention().me() : plan.settings().me();
        int te = option.invention() != null ? option.invention().te() : plan.settings().te();
        return new Ranked(choice, owned, plan.source(), me, te, result.productId(), result.productName(),
                option.manufacturing().units(), option.totalCost(), option.profit(), option.iskPerHour(),
                option.manufacturing().time().plus(option.plan().extraTime()), result.skills().canBuild(), null);
    }

    static List<Ranked> ordered(List<Ranked> ranked) {
        return ranked.stream()
                .sorted(Comparator.comparing(Ranked::canBuild).reversed()
                        .thenComparing(Comparator.comparingDouble(Ranked::iskPerHour).reversed()))
                .toList();
    }

    public static List<Ranked> filtered(List<Ranked> ranked, Set<TechLevel> techLevels, String category) {
        return ranked.stream()
                .filter(row -> techLevels.contains(row.techLevel()))
                .filter(row -> category == null || category.equals(row.choice().categoryName()))
                .toList();
    }

    public static List<String> categories(List<Ranked> ranked) {
        return ranked.stream().map(row -> row.choice().categoryName()).filter(name -> name != null)
                .distinct().sorted().toList();
    }
}
