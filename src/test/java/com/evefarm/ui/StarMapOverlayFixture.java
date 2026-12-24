package com.evefarm.ui;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.Shortcuts;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.SystemKills;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlayScene.Line;
import com.evefarm.ui.StarMapOverlayScene.Words;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

final class StarMapOverlayFixture {

    static final StarMap MAP = StarMapFixture.newEden();

    static StarMapOverlaySettings settings() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        return new StarMapOverlaySettings(new SettingsDao(database));
    }

    static int at(long system) {
        return MAP.indexOf(system);
    }

    static List<Integer> way(long... systems) {
        return LongStream.of(systems).mapToObj(StarMapOverlayFixture::at).toList();
    }

    static Live lost(Map<Long, Integer> ships) {
        return new Live(ships.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                lost -> new SystemKills(lost.getValue(), 0, 0))), Map.of(), Map.of(), List.of(), Map.of(), Map.of(),
                null, List.of());
    }

    static StarMapOverlayScene scene(long here, List<Integer> way, Live live, Crew crew,
                                     StarMapOverlaySettings settings) {
        return scene(MAP, at(here), way, live, crew, Set.of(), settings);
    }

    static StarMapOverlayScene scene(StarMap map, int here, List<Integer> way, Live live, Crew crew,
                                     Set<Integer> avoided, StarMapOverlaySettings settings) {
        StarMapLook look = StarMapLook.of(StarMapLayer.SECURITY, map, live, MyData.NONE, StarMapOverlayScene.COLORS);
        return StarMapOverlayScene.of(new StarMapCloseUp(map), look, here, way, Shortcuts.NONE, avoided, crew, live,
                settings);
    }

    static List<String> texts(StarMapOverlayScene scene) {
        return scene.lines().stream().map(Line::words)
                .map(words -> words.stream().map(Words::text).collect(Collectors.joining())).toList();
    }

    private StarMapOverlayFixture() {
    }
}
