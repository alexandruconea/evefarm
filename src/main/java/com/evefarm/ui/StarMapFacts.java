package com.evefarm.ui;

import com.evefarm.model.Incursion;
import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.util.DateUtil;
import com.evefarm.util.Text;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class StarMapFacts {

    record Fact(String name, String value) {
    }

    static List<Fact> of(StarMap map, int system, Live live, MyData mine, List<String> pilots) {
        long id = map.system(system).id();
        List<Fact> facts = new ArrayList<>();
        if (!pilots.isEmpty()) {
            facts.add(new Fact("Here now", String.join(", ", pilots)));
        }
        addHolder(facts, live, live.holders().get(id));
        if (live.countedAt() != null) {
            SystemKills kills = live.kills().getOrDefault(id, SystemKills.NONE);
            facts.add(new Fact("Jumps (1 h)", StarMapLook.count(live.jumps().getOrDefault(id, 0))));
            facts.add(new Fact("Ships lost (1 h)", StarMapLook.count(kills.ships())));
            facts.add(new Fact("Pods lost (1 h)", StarMapLook.count(kills.pods())));
            facts.add(new Fact("NPCs killed (1 h)", StarMapLook.count(kills.npcs())));
        }
        WarfareSystem warfare = live.warfare().get(id);
        if (warfare != null) {
            facts.add(new Fact("Occupied by", live.name(warfare.occupierId())));
            facts.add(new Fact("Contested", StarMapLook.percent(warfare.contested())));
        }
        live.incursions().stream().filter(incursion -> incursion.systemIds().contains(id)).findFirst()
                .ifPresent(incursion -> facts.add(new Fact("Incursion", describe(incursion, id))));
        if (mine.assets().getOrDefault(id, 0.0) > 0) {
            facts.add(new Fact("Your assets", StarMapLook.isk(mine.assets().get(id))));
        }
        if (mine.npcKills().getOrDefault(id, 0) > 0) {
            facts.add(new Fact("Your NPC kills", StarMapLook.count(mine.npcKills().get(id))));
        }
        return facts;
    }

    static List<Fact> wormholes(StarMap map, int system, Shortcuts shortcuts, Instant now) {
        long id = map.system(system).id();
        return shortcuts.at(system).stream().map(hole -> new Fact(id == hole.hub()
                ? map.system(map.indexOf(hole.system())).name() : hole.hubName(),
                Stream.of(hole.signatureIn(id), hole.size().largestShips(),
                        left(Duration.between(now, hole.closesAt())))
                        .filter(part -> !part.isBlank()).collect(Collectors.joining("  ·  ")))).toList();
    }

    private static String left(Duration left) {
        return left.toHours() < 1 ? "< 1 h" : left.toHours() + " h";
    }

    private static void addHolder(List<Fact> facts, Live live, SystemHolder holder) {
        if (holder == null) {
            return;
        }
        facts.add(new Fact("Held by", live.name(holder.ownerId())));
        if (holder.defense() != null) {
            facts.add(new Fact("Defense multiplier", String.format(Locale.US, "%.1f", holder.defense())));
        }
        if (holder.vulnerableFrom() != null && holder.vulnerableUntil() != null) {
            facts.add(new Fact("Vulnerable", DateUtil.formatEveHour(holder.vulnerableFrom()) + " – "
                    + DateUtil.formatEveHour(holder.vulnerableUntil()) + " EVE"));
        }
    }

    private static String describe(Incursion incursion, long system) {
        return Text.titleCase(incursion.state()) + ", " + StarMapLook.percent(incursion.influence())
                + (incursion.stagingSystemId() == system ? ", staging system" : "");
    }

    private StarMapFacts() {
    }
}
