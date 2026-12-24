package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.model.JumpShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.evefarm.model.JumpShipFixture.ARCHON;
import static com.evefarm.model.JumpShipFixture.PANTHER;
import static com.evefarm.model.JumpShipFixture.RHEA;
import static com.evefarm.model.JumpShipFixture.RORQUAL;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpShipDaoTest {

    private JumpShipDao dao;

    @BeforeEach
    void setUp() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        dao = new JumpShipDao(database);
    }

    @Test
    void theShipsAreReadBackByRangeWithTheFreightersFirst() {
        List<JumpShip> ships = List.of(RHEA, RORQUAL, PANTHER, ARCHON);

        dao.replaceAll(ships.reversed());

        assertEquals(ships, dao.list());
    }

    @Test
    void aNewListTakesThePlaceOfTheOldOne() {
        dao.replaceAll(List.of(ARCHON, RHEA));

        dao.replaceAll(List.of(PANTHER));

        assertEquals(List.of(PANTHER), dao.list());
    }
}
