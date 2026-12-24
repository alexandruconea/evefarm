package com.evefarm.ui;

import com.evefarm.model.Decryptor;
import com.evefarm.model.InventionSource;
import com.evefarm.service.IndustryService.Option;
import com.evefarm.service.ItemIconService.EveImage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DecryptorOptionsTableModelTest {

    private static final Decryptor ACCELERANT = new Decryptor(34201, "Accelerant Decryptor", 1.2, 2, 10, 1);
    private static final InventionSource WRECKED = new InventionSource(30562, "Wrecked Thruster Sections", true);

    private static Option option(InventionSource relic, Decryptor decryptor) {
        return new Option(relic, decryptor, null, null, null, 0, 0, null, 0, 0, null, 0);
    }

    @Test
    void tech3ShowsTheRelicAndTech2OnlyTheDecryptor() {
        assertShown("No decryptor", null, option(null, null));
        assertShown("Accelerant Decryptor", EveImage.item(34201), option(null, ACCELERANT));
        assertShown("Wrecked Thruster Sections", EveImage.item(30562), option(WRECKED, null));
        assertShown("Wrecked Thruster Sections + Accelerant Decryptor", EveImage.item(30562),
                option(WRECKED, ACCELERANT));
    }

    private static void assertShown(String name, EveImage picture, Option option) {
        EveEntity shown = DecryptorOptionsTableModel.inventedWith(option);
        assertEquals(name, shown.toString());
        assertEquals(picture, shown.image());
    }
}
