package com.evefarm.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainFrameTest {

    @Test
    void theFirstStartUnderTheNewNameSaysHowTheAppWasCalled() {
        String renamed = "\n\nEVE Farm is now called Isolated Tech. Your characters and all your data are here, as you "
                + "left them.";
        assertEquals("Isolated Tech was updated from 1.0.51 to 1.1.0." + renamed,
                MainFrame.updated("1.0.51", "1.1.0"));
        assertEquals("Isolated Tech was updated from 1.0.7 to 1.1.0." + renamed, MainFrame.updated("1.0.7", "1.1.0"));
        assertEquals("Isolated Tech was updated from 1.1.0 to 1.1.1.", MainFrame.updated("1.1.0", "1.1.1"));
    }
}
