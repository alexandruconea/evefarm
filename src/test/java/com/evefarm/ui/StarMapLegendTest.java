package com.evefarm.ui;

import com.evefarm.model.StarMapFixture;
import com.evefarm.model.WarfareSystem;
import com.evefarm.service.StarMapLiveService.Live;
import com.evefarm.service.StarMapService.MyData;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.evefarm.model.StarMapFixture.AHBAZON;
import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.ASHAB;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarMapLegendTest {

    private final StarMapLook warfare = StarMapLook.of(StarMapLayer.WARFARE, StarMapFixture.newEden(),
            new Live(Map.of(), Map.of(), Map.of(), List.of(), Map.of(AHBAZON, new WarfareSystem(500_001, 0.2), ASHAB,
                    new WarfareSystem(500_003, 0.4), AMARR, new WarfareSystem(500_004, 0.1)), Map.of(500_001L,
                    "Caldari State", 500_003L, "Amarr Empire", 500_004L, "Gallente Federation"), Instant.EPOCH,
                    List.of()), MyData.NONE, StarMapColors.ofTheme());
    private final JPanel map = new JPanel();

    @Test
    void namesThatDoNotFitNextToEachOtherStandOneBelowTheOther() {
        map.setSize(900, 500);
        Dimension oneRow = StarMapLegend.size(warfare, map);
        int line = map.getFontMetrics(map.getFont()).getHeight();
        map.setSize(oneRow.width + 40, 500);
        Dimension stacked = StarMapLegend.size(warfare, map);

        assertTrue(stacked.width < oneRow.width / 2 && stacked.height == oneRow.height + 2 * line);
        BufferedImage picture = new BufferedImage(900, 500, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        StarMapLegend.paint(g, warfare, map, 10, 10);
        g.dispose();
        for (int i = 0; i < 3; i++) {
            assertEquals(warfare.legend().get(i).color(), new Color(picture.getRGB(10 + 8 + 5,
                    10 + 5 + i * line + line / 2)));
        }
    }

    @Test
    void theRingsOfTheWormholesAreExplainedOnlyWhenThereAreAny() {
        assertEquals(new Dimension(), StarMapLegend.ringsSize(List.of(), map));
        List<StarMapLook.LegendEntry> rings = List.of(new StarMapLook.LegendEntry(Color.ORANGE, "Turnur"),
                new StarMapLook.LegendEntry(Color.MAGENTA, "Thera"));
        Dimension size = StarMapLegend.ringsSize(rings, map);
        BufferedImage picture = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        StarMapLegend.paintRings(g, StarMapColors.ofTheme(), rings, map, 0, 0);
        g.dispose();
        assertEquals(Color.ORANGE, new Color(picture.getRGB(8, size.height / 2)));
    }
}
