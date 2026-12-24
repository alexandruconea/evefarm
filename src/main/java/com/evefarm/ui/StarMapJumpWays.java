package com.evefarm.ui;

import com.evefarm.model.JumpTrip;
import com.evefarm.model.StarSystem;
import com.evefarm.service.JumpPlanner.Way;
import com.evefarm.service.StarMapLiveService.Live;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class StarMapJumpWays extends JPanel {

    private record Row(Way way, String name, String cost, String through, int losses, String everyStop) {
    }

    private static final int FEW = 2;

    private final Consumer<Way> onTaken;
    private final Consumer<Way> onPointed;
    private final List<RadioTile> tiles = new ArrayList<>();
    private List<Row> shown = List.of();

    StarMapJumpWays(Consumer<Way> onTaken, Consumer<Way> onPointed) {
        this.onTaken = onTaken;
        this.onPointed = onPointed;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(0, 0, TileLine.PADDING, 0));
    }

    void show(StarMapJumps jumps, Function<JumpTrip, String> price, Live live) {
        List<Way> ways = jumps.ways();
        List<Row> rows = ways.size() < 2 ? List.of() : ways.stream().map(way -> new Row(way,
                name(way, jumps.trip(way)), cost(jumps.trip(way), price), through(jumps, way),
                losses(jumps, way, live), everyStop(jumps, way))).toList();
        if (!rows.equals(shown)) {
            shown = rows;
            rebuild();
        }
        setVisible(!shown.isEmpty());
        if (!shown.isEmpty()) {
            tiles.get(ways.indexOf(jumps.way())).choose();
        }
    }

    private void rebuild() {
        removeAll();
        tiles.clear();
        ButtonGroup group = new ButtonGroup();
        for (Row row : shown) {
            RadioTile tile = new RadioTile(group, row.name() + ", " + row.through(), content(row),
                    () -> onTaken.accept(row.way()));
            tile.setToolTipText(row.everyStop());
            tile.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    onPointed.accept(row.way());
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    onPointed.accept(Way.NONE);
                }
            });
            tiles.add(tile);
            StarMapSystemPane.add(this, tile, 0);
        }
        revalidate();
        repaint();
    }

    private static JComponent content(Row row) {
        JPanel content = new JPanel(new GridLayout(2, 1));
        content.setOpaque(false);
        content.add(line(new JLabel(row.name()), new JLabel(row.cost())));
        JLabel losses = new JLabel(row.losses() == 0 ? "" : StarMapJumpSteps.lost(row.losses()));
        losses.setForeground(UiColors.danger());
        content.add(line(UiColors.mutedLabel(row.through()), losses));
        return content;
    }

    private static JComponent line(JLabel text, JLabel value) {
        JPanel line = new JPanel(new BorderLayout(TileLine.GAP, 0));
        line.setOpaque(false);
        text.putClientProperty("html.disable", Boolean.TRUE);
        line.add(text, BorderLayout.CENTER);
        line.add(value, BorderLayout.EAST);
        return line;
    }

    private static String name(Way way, JumpTrip trip) {
        return StarMapJumpPane.headline(way) + (way.endsThroughGates() ? ""
                : "  ·  " + JumpText.minutes(trip.waiting()));
    }

    private static String cost(JumpTrip trip, Function<JumpTrip, String> price) {
        return trip.jumps().isEmpty() ? "" : price.apply(trip).isEmpty() ? JumpText.distance(trip.lightYears())
                : price.apply(trip);
    }

    static String through(StarMapJumps jumps, Way way) {
        List<List<String>> regions = jumps.ways().stream().map(each -> regions(jumps, each)).toList();
        boolean different = regions.stream().noneMatch(List::isEmpty)
                && regions.stream().distinct().count() == regions.size();
        boolean many = jumps.ways().stream().allMatch(each -> jumps.between(each).size() > FEW);
        return "via " + String.join(", ", many && different ? regions(jumps, way)
                : jumps.between(way).stream().map(StarSystem::name).toList());
    }

    private static List<String> regions(StarMapJumps jumps, Way way) {
        return jumps.between(way).stream().map(StarSystem::region).distinct()
                .filter(region -> !region.equals(jumps.from().region()) && !region.equals(jumps.to().region()))
                .toList();
    }

    private static Stream<StarSystem> systems(StarMapJumps jumps, Way way) {
        return Stream.concat(way.stops().stream(), way.gates().stream().skip(1)).map(jumps.map()::system);
    }

    private static int losses(StarMapJumps jumps, Way way, Live live) {
        return systems(jumps, way).filter(system -> !system.equals(jumps.from()) && !system.equals(jumps.to()))
                .mapToInt(system -> StarMapJumpSteps.losses(system, live)).sum();
    }

    private static String everyStop(StarMapJumps jumps, Way way) {
        return systems(jumps, way).map(StarSystem::name).collect(Collectors.joining(" > "));
    }
}
