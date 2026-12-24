package com.evefarm.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.util.FontUtils;

public final class NewEdenLaf extends FlatDarkLaf {

    public static final String NAME = "New Eden";

    static final String FONT = "Isolated Sans";

    public NewEdenLaf() {
        FontUtils.registerFontFamilyLoader(FONT, NewEdenLaf::loadFont);
    }

    private static void loadFont() {
        FontUtils.installFont(NewEdenLaf.class.getResource("/fonts/IsolatedSans-Regular.ttf"));
        FontUtils.installFont(NewEdenLaf.class.getResource("/fonts/IsolatedSans-Bold.ttf"));
    }

    @Override
    public String getName() {
        return NAME;
    }
}
