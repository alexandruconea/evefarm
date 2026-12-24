package com.evefarm.ui;

import com.evefarm.ui.StarMapCamera.Spot;
import com.evefarm.ui.StarMapHistory.Place;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StarMapHistoryTest {

    private static final Place START = place(-1);
    private static final Place JITA = place(1);
    private static final Place AMARR = place(2);
    private static final Place HEK = place(3);

    private final StarMapHistory history = new StarMapHistory();

    private static Place place(int system) {
        return new Place(system, new Spot(system, system, 52), 1);
    }

    @Test
    void youGoBackAndForwardThroughThePlaces() {
        history.moved(START, JITA);
        history.moved(JITA, AMARR);
        assertNull(history.next());

        assertEquals(JITA, history.back(AMARR));
        assertEquals(START, history.back(JITA));
        assertNull(history.previous());
        assertEquals(JITA, history.next());
        assertEquals(JITA, history.forward(START));
        assertEquals(AMARR, history.forward(JITA));
        assertEquals(JITA, history.previous());
    }

    @Test
    void aNewPlaceTakesTheOnesAheadAway() {
        history.moved(START, JITA);
        history.moved(JITA, AMARR);
        history.back(AMARR);

        history.moved(JITA, HEK);

        assertNull(history.next());
        assertEquals(JITA, history.previous());
    }

    @Test
    void stayingInTheSamePlaceIsNotAStep() {
        history.moved(START, JITA);
        history.back(JITA);

        history.moved(START, START);

        assertNull(history.previous());
        assertEquals(JITA, history.next());
    }

    @Test
    void aClosedSystemIsOneStepBackUntilYouOpenTheNextOne() {
        history.moved(START, JITA);
        history.closed(JITA);
        assertEquals(JITA, history.back(START));
        assertNull(history.next());
        assertEquals(START, history.previous());

        history.closed(JITA);
        history.moved(START, AMARR);
        assertEquals(JITA, history.back(AMARR));
        assertEquals(AMARR, history.next());
    }

    @Test
    void openingAClosedSystemAgainIsNotAStep() {
        history.moved(START, JITA);
        history.closed(JITA);

        history.moved(START, JITA);

        assertEquals(START, history.previous());
    }

    @Test
    void theLastHundredPlacesAreKept() {
        for (int system = 0; system < 150; system++) {
            history.moved(place(system), place(system + 1));
        }

        int steps = 0;
        Place here = place(150);
        while (history.previous() != null) {
            here = history.back(here);
            steps++;
        }

        assertEquals(100, steps);
        assertEquals(place(50), here);
        history.clear();
        assertNull(history.next());
    }
}
