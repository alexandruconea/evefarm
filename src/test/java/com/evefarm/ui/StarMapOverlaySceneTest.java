package com.evefarm.ui;

import com.evefarm.model.Shortcuts;
import com.evefarm.model.WormholeFixture;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import com.evefarm.ui.StarMapOverlayScene.Crew;
import com.evefarm.ui.StarMapOverlaySettings.Amount;
import com.evefarm.ui.StarMapOverlaySettings.Part;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.HOME_IN_DELVE;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.NIYABAINEN;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.URLEN;
import static com.evefarm.ui.StarMapOverlayFixture.MAP;
import static com.evefarm.ui.StarMapOverlayFixture.at;
import static com.evefarm.ui.StarMapOverlayFixture.lost;
import static com.evefarm.ui.StarMapOverlayFixture.scene;
import static com.evefarm.ui.StarMapOverlayFixture.settings;
import static com.evefarm.ui.StarMapOverlayFixture.texts;
import static com.evefarm.ui.StarMapOverlayFixture.way;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapOverlaySceneTest {

    private static final List<Integer> TO_AMARR = way(JITA, PERIMETER, AHBAZON, AMARR);

    private final StarMapOverlaySettings settings = settings();

    @Test
    void theSystemsAroundYouAreCountedInJumps() {
        assertEquals(Map.of(at(JITA), 0), StarMapOverlayScene.around(MAP, at(JITA), 0));
        assertEquals(Map.of(at(JITA), 0, at(PERIMETER), 1, at(NIYABAINEN), 1),
                StarMapOverlayScene.around(MAP, at(JITA), 1));
        assertEquals(3, StarMapOverlayScene.around(MAP, at(JITA), 9).get(at(AMARR)));
        assertEquals(Map.of(at(HOME_IN_DELVE), 0), StarMapOverlayScene.around(MAP, at(HOME_IN_DELVE), 9));
    }

    @Test
    void theLinesSayWhereYouAreAndWhereYouGo() {
        StarMapOverlayScene scene = scene(JITA, TO_AMARR, Live.NONE, Crew.NOBODY, settings);

        assertEquals(List.of("Jita  0.9", "Kimotoro  ·  The Forge", "3 jumps to Amarr  ·  next Perimeter"),
                texts(scene));
        assertTrue(scene.lines().getFirst().title());
        assertEquals(List.of("1 jump to Amarr"), texts(scene(AHBAZON, way(AHBAZON, AMARR), Live.NONE, Crew.NOBODY,
                settings)).subList(2, 3));
    }

    @Test
    void theNextDangerOnTheWayIsNamed() {
        Live live = lost(Map.of(JITA, 1, AHBAZON, 7, AMARR, 2, NIYABAINEN, 9));

        assertEquals(List.of("1 ship lost here in the last hour", "7 ships lost in Ahbazon, 2 jumps ahead"),
                texts(scene(JITA, TO_AMARR, live, Crew.NOBODY, settings)).stream().skip(3).toList());

        settings.set(Amount.DANGER, 8);
        StarMapOverlayScene calm = scene(JITA, TO_AMARR, live, Crew.NOBODY, settings);
        assertEquals(3, calm.lines().size());
        assertEquals(Map.of(at(NIYABAINEN), 9), calm.lost());
    }

    @Test
    void whatYouTurnOffIsLeftOut() {
        Live live = lost(Map.of(JITA, 1, AHBAZON, 7));
        for (Part part : List.of(Part.SYSTEM, Part.REGION, Part.WAY, Part.LOSSES, Part.DANGER_AHEAD, Part.OTHERS,
                Part.AVOIDED)) {
            settings.show(part, false);
        }

        StarMapOverlayScene scene = scene(MAP, at(JITA), TO_AMARR, live, new Crew(1, Map.of(at(URLEN), List.of(2L))),
                Set.of(at(AHBAZON)), settings);

        assertEquals(List.of(), scene.lines());
        assertEquals(List.of(), scene.way());
        assertEquals(Map.of(), scene.lost());
        assertEquals(Set.of(), scene.avoided());
        assertEquals(new Crew(1, Map.of()), scene.crew());
    }

    @Test
    void theWholeWayIsShownHoweverFarItGoes() {
        settings.set(Amount.JUMPS, 1);

        assertEquals(Map.of(at(JITA), 0, at(PERIMETER), 1, at(NIYABAINEN), 1, at(AHBAZON), 2, at(AMARR), 3),
                scene(JITA, TO_AMARR, Live.NONE, Crew.NOBODY, settings).jumps());
    }

    @Test
    void theTextCanStandApartFromTheMap() {
        StarMapOverlayScene both = scene(JITA, TO_AMARR, Live.NONE, Crew.NOBODY, settings);

        StarMapOverlayScene text = both.onlyLines();
        StarMapOverlayScene map = both.withoutLines();

        assertEquals(both.lines(), text.lines());
        assertNull(text.map());
        assertEquals(Set.of(), text.jumps().keySet());
        assertEquals(List.of(), map.lines());
        assertSame(MAP, map.map());
        assertEquals(both.way(), map.way());
        assertEquals("Opening", StarMapOverlayScene.saying("Opening").withoutLines().message());
        assertNull(StarMapOverlayScene.saying("Opening").onlyLines().message());
    }

    @Test
    void theSameSurroundingsMakeTheSameScene() {
        assertEquals(scene(JITA, TO_AMARR, Live.NONE, Crew.NOBODY, settings).lines(),
                scene(JITA, TO_AMARR, Live.NONE, Crew.NOBODY, settings).lines());
        assertEquals(StarMapOverlayScene.saying("Opening"), StarMapOverlayScene.saying("Opening"));
    }

    @Test
    void whileItMovesOnTheSystemsYouLeaveStayInSight() {
        settings.set(Amount.JUMPS, 1);
        StarMapOverlayScene before = scene(JITA, List.of(), Live.NONE, Crew.NOBODY, settings);
        StarMapOverlayScene after = scene(PERIMETER, List.of(), Live.NONE, Crew.NOBODY, settings);

        StarMapOverlayScene moving = after.arrivingFrom(before, 1);

        assertEquals(Set.of(at(JITA), at(PERIMETER), at(NIYABAINEN), at(AHBAZON)), moving.jumps().keySet());
        assertEquals(after.here(), moving.here());
    }

    private static StarMapOverlayScene with(StarMapOverlayScene scene, int system, Point2D place) {
        Map<Integer, Point2D> places = new HashMap<>(scene.places());
        if (place == null) {
            places.remove(system);
        } else {
            places.put(system, place);
        }
        return new StarMapOverlayScene(scene.closeUp(), scene.look(), scene.here(), scene.jumps(), places, scene.way(),
                scene.lost(), scene.avoided(), scene.crew(), scene.lines(), scene.message());
    }

    @Test
    void whatFindsAnotherPlaceMovesThereSlowly() {
        StarMapOverlayScene after = scene(JITA, List.of(), Live.NONE, Crew.NOBODY, settings);
        Point2D now = after.places().get(at(AMARR));
        StarMapOverlayScene before = with(after, at(AMARR), new Point2D.Double(now.getX() + 2, now.getY() - 4));

        assertEquals(before.places().get(at(AMARR)), after.arrivingFrom(before, 1).places().get(at(AMARR)));
        assertEquals(new Point2D.Double(now.getX() + 1, now.getY() - 2),
                after.arrivingFrom(before, 0.5).places().get(at(AMARR)));
        assertEquals(now, after.arrivingFrom(before, 0).places().get(at(AMARR)));
    }

    @Test
    void theWayBackIsShortEvenWhenTheLastSystemHasNoRoomAnymore() {
        StarMapOverlayScene before = scene(PERIMETER, List.of(), Live.NONE, Crew.NOBODY, settings);
        StarMapOverlayScene after = scene(AHBAZON, List.of(), Live.NONE, Crew.NOBODY, settings);

        assertEquals(after.wayBack(before).distance(0, 0),
                with(after, at(PERIMETER), null).wayBack(before).distance(0, 0), 0.001);
    }

    @Test
    void throughALongGateItIsOnlyAShortWay() {
        settings.set(Amount.JUMPS, 1);
        StarMapOverlayScene before = scene(PERIMETER, List.of(), Live.NONE, Crew.NOBODY, settings);
        StarMapOverlayScene after = scene(AHBAZON, List.of(), Live.NONE, Crew.NOBODY, settings);

        double away = after.wayBack(before).distance(0, 0);
        StarMapOverlayScene start = after.arrivingFrom(before, 1);
        StarMapOverlayScene end = after.arrivingFrom(before, 0);

        assertEquals(before.places().get(at(PERIMETER)).distance(before.places().get(at(AHBAZON))), away, 0.001);
        assertTrue(away < 2.6, "it was " + away);
        assertEquals(before.places().get(at(JITA)).distance(before.places().get(at(AHBAZON))),
                start.places().get(at(JITA)).distance(start.places().get(at(AHBAZON))), 0.001);
        after.places().forEach((system, place) -> assertEquals(0, place.distance(end.places().get(system)), 0.001));
    }

    private static String wayLine(Shortcuts shortcuts, long... way) {
        StarMapLook look = StarMapLook.of(StarMapLayer.SECURITY, MAP, Live.NONE, MyData.NONE,
                StarMapOverlayScene.COLORS);
        List<Integer> systems = StarMapOverlayFixture.way(way);
        return texts(StarMapOverlayScene.of(new StarMapCloseUp(MAP), look, systems.getFirst(), systems, shortcuts,
                Set.of(), Crew.NOBODY, Live.NONE, StarMapOverlayFixture.settings())).getLast();
    }

    @Test
    void theWayNamesTheWormholeToWarpToAndCountsThera() {
        Shortcuts thera = Shortcuts.of(MAP, List.of(WormholeFixture.fromThera(PERIMETER, "THE-001", "PER-001"),
                WormholeFixture.fromThera(HOME_IN_DELVE, "THE-002", "DEL-001")));

        assertEquals("3 jumps to 1DQ1-A  ·  next Perimeter", wayLine(thera, JITA, PERIMETER, HOME_IN_DELVE));
        assertEquals("2 jumps to 1DQ1-A  ·  next wormhole PER-001 to Thera",
                wayLine(thera, PERIMETER, HOME_IN_DELVE));
        assertEquals("1 jump to 1DQ1-A  ·  next wormhole TUR-001 to 1DQ1-A",
                wayLine(Shortcuts.of(MAP, List.of(WormholeFixture.fromTurnur(JITA, HOME_IN_DELVE))), JITA,
                        HOME_IN_DELVE));
    }
}
