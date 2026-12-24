package com.evefarm.ui;

import com.evefarm.db.dao.SettingsDao;
import com.evefarm.model.EveCharacter;
import com.evefarm.service.CharacterLocationService;
import com.evefarm.service.CharacterLocationService.Located;
import com.evefarm.service.CharacterService;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.Timer;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class StarMapFollower {

    static final String NOBODY = "(nobody)";
    static final int ASK_MILLIS = 5_000;
    static final int AFTER_FAILURE_MILLIS = 20_000;

    private final CharacterLocationService locationService;
    private final SettingsDao settingsDao;
    private final BooleanSupplier watched;
    private final Consumer<Located> listener;
    private final Runnable changed;
    private final CharacterCombo combo;
    private final JComponent chooser;
    private final AtomicInteger generation = new AtomicInteger();
    private final Timer next = new Timer(ASK_MILLIS, e -> askIfWatched());
    private EveCharacter followed;
    private boolean asking;
    private boolean filling;

    StarMapFollower(CharacterLocationService locationService, CharacterService characterService,
                    SettingsDao settingsDao, BooleanSupplier watched, Consumer<Located> listener, Runnable changed) {
        this.locationService = locationService;
        this.settingsDao = settingsDao;
        this.watched = watched;
        this.listener = listener;
        this.changed = changed;
        next.setRepeats(false);
        combo = new CharacterCombo(characterService, List.of(NOBODY));
        combo.setToolTipText("The map moves along with this character when they jump. Isolated Tech asks EVE every "
                + ASK_MILLIS / 1000 + " seconds where they are, only while the map or its overlay is open.");
        combo.addActionListener(e -> chosen());
        chooser = WrapFlowLayout.group(new JLabel("Follow:"), combo);
        chooser.setVisible(false);
    }

    JComponent chooser() {
        return chooser;
    }

    EveCharacter followed() {
        return followed;
    }

    int waitMillis() {
        return next.isRunning() ? next.getInitialDelay() : 0;
    }

    void reload() {
        filling = true;
        try {
            combo.reload(NOBODY);
            String saved = settingsDao.getOrDefault(SettingsDao.STAR_MAP_FOLLOWED, "");
            if (saved.matches("\\d{1,18}")) {
                combo.find(Long.parseLong(saved))
                        .ifPresent(character -> combo.setSelectedItem(character.characterName()));
            }
        } finally {
            filling = false;
        }
        chooser.setVisible(combo.hasCharacters());
        EveCharacter before = followed;
        followed = combo.selectedCharacter();
        if (before != null && (followed == null || followed.characterId() != before.characterId())) {
            startAnew();
        }
    }

    void followSomebody() {
        reload();
        if (followed == null) {
            combo.first().ifPresent(main -> combo.setSelectedItem(main.characterName()));
        }
    }

    private void chosen() {
        EveCharacter now = combo.selectedCharacter();
        if (filling || Objects.equals(now, followed)) {
            return;
        }
        followed = now;
        settingsDao.set(SettingsDao.STAR_MAP_FOLLOWED, now == null ? "" : String.valueOf(now.characterId()));
        startAnew();
        ask();
    }

    private void startAnew() {
        generation.incrementAndGet();
        asking = false;
        next.stop();
        changed.run();
    }

    void askIfWatched() {
        if (watched.getAsBoolean()) {
            ask();
        } else {
            askAgainIn(ASK_MILLIS);
        }
    }

    void ask() {
        if (followed == null || asking) {
            return;
        }
        asking = true;
        next.stop();
        EveCharacter character = followed;
        BackgroundLoader.load(generation, () -> locationService.locate(character), found -> {
            asking = false;
            askAgainIn(found.systemId() == null ? AFTER_FAILURE_MILLIS : ASK_MILLIS);
            listener.accept(found);
        }, "where the followed character is", failure -> {
            asking = false;
            askAgainIn(AFTER_FAILURE_MILLIS);
        });
    }

    private void askAgainIn(int millis) {
        next.setInitialDelay(millis);
        next.restart();
    }
}
