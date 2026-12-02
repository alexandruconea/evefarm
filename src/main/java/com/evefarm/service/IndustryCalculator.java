package com.evefarm.service;

import com.evefarm.model.Decryptor;
import com.evefarm.model.IndustryActivity;
import com.evefarm.model.ItemKind;
import com.evefarm.model.SkillRequirement;
import com.evefarm.model.StructureRig;
import com.evefarm.model.TypeQuantity;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;

public final class IndustryCalculator {

    public static final double SCC_SURCHARGE = 0.04;
    public static final double NPC_STATION_TAX = 0.0025;
    public static final double BASE_SALES_TAX = 0.075;
    public static final double MIN_BROKER_FEE = 100;
    public static final double BASE_BROKER_FEE = 0.03;
    public static final int INVENTED_BASE_ME = 2;
    public static final int INVENTED_BASE_TE = 4;
    public static final int MAX_ME = 10;
    public static final int MAX_TE = 20;
    private static final double SCIENCE_JOB_SHARE = 0.02;
    private static final int INDUSTRY = 3380;
    private static final int ADVANCED_INDUSTRY = 3388;
    private static final int MASS_PRODUCTION = 3387;
    private static final int ADVANCED_MASS_PRODUCTION = 24625;
    private static final int ACCOUNTING = 16622;
    private static final int BROKER_RELATIONS = 3446;
    private static final int REACTIONS = 45746;
    private static final int MASS_REACTIONS = 45748;
    private static final int ADVANCED_MASS_REACTIONS = 45749;
    private static final int MUTAGENIC_STABILIZATION = 81896;
    private static final Map<Integer, Double> FASTER_BUILD_IMPLANTS = Map.of(27170, 0.01, 27167, 0.02, 27171, 0.04);
    private static final Set<Integer> ONE_PERCENT_FASTER_SKILLS = Set.of(3395, 3396, 3397, 3398, 3400, 11433, 11441,
            11442, 11443, 11444, 11445, 11446, 11447, 11448, 11449, 11450, 11451, 11452, 11453, 11454, 11455, 11529,
            52307, 77725, 81050);
    private static final Set<Integer> ENCRYPTION_SKILLS = Set.of(3408, 21790, 21791, 23087, 23121, 52308, 55025);

    public enum Structure {
        NPC_STATION("NPC station", 1.0, 1.0, 1.0, null, false),
        RAITARU("Raitaru", 0.99, 0.85, 0.97, StructureRig.Size.M, false),
        AZBEL("Azbel", 0.99, 0.80, 0.96, StructureRig.Size.L, false),
        SOTIYO("Sotiyo", 0.99, 0.70, 0.95, StructureRig.Size.XL, false),
        ATHANOR("Athanor", 1.0, 1.0, 1.0, StructureRig.Size.M, true),
        TATARA("Tatara", 1.0, 0.75, 1.0, StructureRig.Size.L, true);

        public static final List<Structure> BUILD_SITES = List.of(NPC_STATION, RAITARU, AZBEL, SOTIYO);
        public static final List<Structure> REACTION_SITES = List.of(ATHANOR, TATARA);

        private final String label;
        private final double materialMultiplier;
        private final double timeMultiplier;
        private final double costMultiplier;
        private final StructureRig.Size rigSize;
        private final boolean reactions;

        Structure(String label, double materialMultiplier, double timeMultiplier, double costMultiplier,
                  StructureRig.Size rigSize, boolean reactions) {
            this.label = label;
            this.materialMultiplier = materialMultiplier;
            this.timeMultiplier = timeMultiplier;
            this.costMultiplier = costMultiplier;
            this.rigSize = rigSize;
            this.reactions = reactions;
        }

        public StructureRig.Size rigSize() {
            return rigSize;
        }

        public boolean fits(StructureRig rig) {
            return rigSize != null && rig.size() == rigSize && rig.reaction() == reactions;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum Security {
        HIGH,
        LOW,
        NULL;

        public static Security of(double roundedSecurity) {
            if (roundedSecurity >= 0.5) {
                return HIGH;
            }
            return roundedSecurity > 0 ? LOW : NULL;
        }
    }

    public record Facility(Structure structure, List<StructureRig> rigs, Security security, double taxRate) {

        public Facility {
            rigs = fitted(structure, rigs == null ? List.of() : rigs, security);
        }

        public Facility(Structure structure, Security security, double taxRate) {
            this(structure, List.of(), security, taxRate);
        }

        public double materialMultiplier(ItemKind kind) {
            double multiplier = structure.materialMultiplier;
            for (StructureRig rig : rigsFor(kind)) {
                multiplier *= 1 - rig.material() * strength(rig, security);
            }
            return multiplier;
        }

        public double timeMultiplier(ItemKind kind) {
            double multiplier = structure.timeMultiplier;
            for (StructureRig rig : rigsFor(kind)) {
                multiplier *= 1 - rig.time() * strength(rig, security);
            }
            return multiplier;
        }

        public List<StructureRig> rigsFor(ItemKind kind) {
            return rigs.stream().filter(rig -> rig.affects(kind)).toList();
        }

        public static double strength(StructureRig rig, Security security) {
            return switch (security) {
                case HIGH -> rig.highSec();
                case LOW -> rig.lowSec();
                case NULL -> rig.nullSec();
            };
        }

        private static List<StructureRig> fitted(Structure structure, List<StructureRig> rigs, Security security) {
            Map<Integer, StructureRig> byFamily = new LinkedHashMap<>();
            for (StructureRig rig : rigs) {
                if (structure.fits(rig)) {
                    byFamily.merge(rig.family(), rig, (kept, other) ->
                            bonus(other, security) > bonus(kept, security) ? other : kept);
                }
            }
            return List.copyOf(byFamily.values());
        }

        private static double bonus(StructureRig rig, Security security) {
            return (rig.material() + rig.time()) * strength(rig, security);
        }

        public double tax() {
            return structure == Structure.NPC_STATION ? NPC_STATION_TAX : taxRate;
        }

        public double jobFee(double estimatedItemValue, double costIndex) {
            return estimatedItemValue * (costIndex * structure.costMultiplier + tax() + SCC_SURCHARGE);
        }
    }

    public record MaterialLine(int typeId, long quantity, double unitPrice) {

        public double total() {
            return quantity * unitPrice;
        }
    }

    public record Jobs(int runs, int runsPerJob, int lines) {

        public int runsPerFullJob() {
            return Math.max(1, runsPerJob > 0 ? Math.min(runs, runsPerJob) : runs);
        }

        public int fullJobs() {
            return runs / runsPerFullJob();
        }

        public int lastJobRuns() {
            return runs % runsPerFullJob();
        }

        public int count() {
            return fullJobs() + (lastJobRuns() > 0 ? 1 : 0);
        }
    }

    public record Manufacturing(List<MaterialLine> materials, double estimatedItemValue, double jobFee, long units,
                                int jobs, Duration time) {
    }

    public record Invention(double chance, int runsPerCopy, int me, int te, double costPerRun) {
    }

    public record Sale(double grossValue, double fees) {

        public double net() {
            return grossValue - fees;
        }
    }

    public static long materialQuantity(long baseQuantity, int runs, int me, double facilityMultiplier) {
        double adjusted = baseQuantity * runs * (1 - me / 100.0) * facilityMultiplier;
        return Math.max(runs, (long) Math.ceil(Math.round(adjusted * 100) / 100.0));
    }

    public static double estimatedItemValue(List<TypeQuantity> materials, int runs,
                                            Map<Integer, Double> adjustedPrices) {
        return materials.stream()
                .mapToDouble(material -> material.quantity() * runs
                        * adjustedPrices.getOrDefault(material.typeId(), 0.0))
                .sum();
    }

    public static double skillTimeMultiplier(List<SkillRequirement> requiredSkills, IntUnaryOperator level) {
        double multiplier = (1 - 0.04 * level.applyAsInt(INDUSTRY)) * (1 - 0.03 * level.applyAsInt(ADVANCED_INDUSTRY));
        for (SkillRequirement skill : requiredSkills) {
            multiplier *= 1 - timeBonusPerLevel(skill.skillId()) * level.applyAsInt(skill.skillId());
        }
        return multiplier;
    }

    private static double timeBonusPerLevel(int skillId) {
        if (skillId == MUTAGENIC_STABILIZATION) {
            return 0.02;
        }
        return ONE_PERCENT_FASTER_SKILLS.contains(skillId) ? 0.01 : 0;
    }

    public static double implantTimeMultiplier(List<Integer> implants) {
        double multiplier = 1;
        for (int implant : implants) {
            multiplier *= 1 - FASTER_BUILD_IMPLANTS.getOrDefault(implant, 0.0);
        }
        return multiplier;
    }

    public static int manufacturingLines(IntUnaryOperator level) {
        return 1 + level.applyAsInt(MASS_PRODUCTION) + level.applyAsInt(ADVANCED_MASS_PRODUCTION);
    }

    public static double reactionTimeMultiplier(IntUnaryOperator level) {
        return 1 - 0.04 * level.applyAsInt(REACTIONS);
    }

    public static int reactionLines(IntUnaryOperator level) {
        return 1 + level.applyAsInt(MASS_REACTIONS) + level.applyAsInt(ADVANCED_MASS_REACTIONS);
    }

    public static double salesTax(IntUnaryOperator level) {
        return BASE_SALES_TAX * (1 - 0.11 * level.applyAsInt(ACCOUNTING));
    }

    public static double brokerFee(IntUnaryOperator level, double factionStanding, double corporationStanding) {
        return Math.max(0, BASE_BROKER_FEE - 0.003 * level.applyAsInt(BROKER_RELATIONS)
                - 0.0003 * factionStanding - 0.0002 * corporationStanding);
    }

    public static boolean hasSkills(List<SkillRequirement> requiredSkills, IntUnaryOperator level) {
        return requiredSkills.stream().allMatch(skill -> level.applyAsInt(skill.skillId()) >= skill.level());
    }

    public static double scienceJobFee(Facility facility, List<TypeQuantity> productMaterials, double costIndex,
                                       Map<Integer, Double> adjustedPrices) {
        return facility.jobFee(SCIENCE_JOB_SHARE * estimatedItemValue(productMaterials, 1, adjustedPrices), costIndex);
    }

    public static Manufacturing manufacture(IndustryActivity activity, ItemKind kind, Jobs jobs, int me, int te,
                                            Facility facility, double costIndex, double timeMultiplier,
                                            Map<Integer, Double> prices, Map<Integer, Double> adjustedPrices) {
        List<MaterialLine> lines = new ArrayList<>();
        double materialMultiplier = facility.materialMultiplier(kind);
        for (TypeQuantity material : activity.materials()) {
            long quantity = jobs.fullJobs() * materialQuantity(material.quantity(), jobs.runsPerFullJob(), me,
                    materialMultiplier);
            if (jobs.lastJobRuns() > 0) {
                quantity += materialQuantity(material.quantity(), jobs.lastJobRuns(), me, materialMultiplier);
            }
            lines.add(new MaterialLine(material.typeId(), quantity, prices.getOrDefault(material.typeId(), 0.0)));
        }
        double estimatedItemValue = estimatedItemValue(activity.materials(), jobs.runs(), adjustedPrices);
        TypeQuantity product = activity.product();
        long units = product == null ? 0 : product.quantity() * jobs.runs();
        double secondsPerRun = activity.timeSeconds() * (1 - te / 100.0) * facility.timeMultiplier(kind)
                * timeMultiplier;
        return new Manufacturing(List.copyOf(lines), estimatedItemValue, facility.jobFee(estimatedItemValue, costIndex),
                units, jobs.count(), Duration.ofSeconds(Math.round(elapsedSeconds(jobs, secondsPerRun))));
    }

    private static double elapsedSeconds(Jobs jobs, double secondsPerRun) {
        int lines = Math.max(1, jobs.lines());
        int rounds = (jobs.fullJobs() + lines - 1) / lines;
        double seconds = rounds * jobs.runsPerFullJob() * secondsPerRun;
        if (jobs.lastJobRuns() > 0 && jobs.fullJobs() % lines == 0) {
            seconds += jobs.lastJobRuns() * secondsPerRun;
        }
        return seconds;
    }

    public static double inventionChance(double baseProbability, int scienceLevels, int encryptionLevel,
                                         double decryptorMultiplier) {
        return Math.min(1.0, baseProbability * (1 + scienceLevels / 30.0 + encryptionLevel / 40.0)
                * decryptorMultiplier);
    }

    public static Invention invent(IndustryActivity invention, int inventedBlueprintId, Decryptor decryptor,
                                   IntUnaryOperator level, double datacoresCost, double decryptorPrice,
                                   double inventionFee, double sourceCost) {
        int science = 0;
        int encryption = 0;
        for (SkillRequirement skill : invention.skills()) {
            if (ENCRYPTION_SKILLS.contains(skill.skillId())) {
                encryption += level.applyAsInt(skill.skillId());
            } else {
                science += level.applyAsInt(skill.skillId());
            }
        }
        long baseRuns = invention.products().stream()
                .filter(product -> product.typeId() == inventedBlueprintId)
                .mapToLong(TypeQuantity::quantity).findFirst().orElse(1);
        double multiplier = decryptor == null ? 1.0 : decryptor.probabilityMultiplier();
        double chance = inventionChance(invention.probability(inventedBlueprintId), science, encryption, multiplier);
        int runs = (int) Math.max(1, baseRuns + (decryptor == null ? 0 : decryptor.runsModifier()));
        int me = INVENTED_BASE_ME + (decryptor == null ? 0 : decryptor.meModifier());
        int te = INVENTED_BASE_TE + (decryptor == null ? 0 : decryptor.teModifier());
        double attemptCost = datacoresCost + (decryptor == null ? 0 : decryptorPrice) + inventionFee + sourceCost;
        double costPerRun = chance > 0 ? attemptCost / (chance * runs) : Double.POSITIVE_INFINITY;
        return new Invention(chance, runs, me, te, costPerRun);
    }

    public static Sale sell(long units, double unitPrice, double salesTax, double brokerFee) {
        double gross = units * unitPrice;
        double broker = gross > 0 && brokerFee > 0 ? Math.max(MIN_BROKER_FEE, gross * brokerFee) : 0;
        return new Sale(gross, gross * salesTax + broker);
    }

    public static double iskPerHour(double profit, Duration time) {
        double hours = time.toSeconds() / 3600.0;
        return hours > 0 ? profit / hours : 0;
    }

    private IndustryCalculator() {
    }
}
