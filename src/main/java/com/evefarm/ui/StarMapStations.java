package com.evefarm.ui;

import com.evefarm.model.AgentRow;
import com.evefarm.model.StarMap;
import com.evefarm.model.StationService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;

import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class StarMapStations extends JPanel {

    private static final long NONE = -1;

    private final ItemIconService icons;
    private final Function<List<Long>, Optional<List<AgentRow>>> agentsAt;
    private final LongConsumer showInAgents;
    private final StarMapAutopilot autopilot;
    private final AtomicInteger reading = new AtomicInteger();
    private String system = "";
    private List<StarMap.Station> stations = List.of();
    private Map<Long, Double> assets = Map.of();
    private Map<Long, List<AgentRow>> agents;
    private String withoutAgents = " ";
    private long opened = NONE;
    private long pointedOut = NONE;
    private boolean bringIntoView;
    private FoldCard openedCard;
    private JComponent pointedOutLine;

    StarMapStations(ItemIconService icons, Function<List<Long>, Optional<List<AgentRow>>> agentsAt,
                    LongConsumer showInAgents, StarMapAutopilot autopilot) {
        this.icons = icons;
        this.agentsAt = agentsAt;
        this.showInAgents = showInAgents;
        this.autopilot = autopilot;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    void show(String newSystem, List<StarMap.Station> here, Map<Long, Double> stationAssets) {
        List<StarMap.Station> ordered = here.stream().sorted(Comparator.comparing(
                station -> StationName.of(station.name(), newSystem), StationName.BY_ORBIT)).toList();
        Map<Long, Double> owned = new HashMap<>();
        ordered.forEach(station -> owned.put(station.id(), stationAssets.getOrDefault(station.id(), 0.0)));
        boolean others = !ordered.equals(stations);
        if (!others && owned.equals(assets)) {
            return;
        }
        system = newSystem;
        stations = ordered;
        assets = owned;
        if (others) {
            agents = null;
            withoutAgents = " ";
            if (stations.size() == 1) {
                opened = stations.getFirst().id();
            }
            readAgents();
        }
        rebuild();
    }

    void readAgents() {
        if (stations.isEmpty()) {
            return;
        }
        List<Long> ids = stations.stream().map(StarMap.Station::id).toList();
        BackgroundLoader.load(reading, () -> agentsAt.apply(ids), found -> {
            agents = found.map(list -> list.stream().collect(Collectors.groupingBy(AgentRow::stationId)))
                    .orElse(null);
            withoutAgents = "The list of agents isn't here yet";
            rebuild();
            if (bringIntoView) {
                bringIntoView = false;
                scrollToOpened();
            }
        }, "the agents of a system");
    }

    void open(long station, long agent) {
        opened = station;
        pointedOut = agent;
        bringIntoView = agents == null;
        rebuild();
        scrollToOpened();
    }

    private void toggle(long station) {
        boolean opening = opened != station;
        opened = opening ? station : NONE;
        pointedOut = NONE;
        rebuild();
        if (opening) {
            scrollToOpened();
        }
    }

    private void scrollToOpened() {
        if (openedCard != null) {
            openedCard.bringIntoView();
        }
        SwingUtilities.invokeLater(() -> {
            if (pointedOutLine != null) {
                pointedOutLine.scrollRectToVisible(new Rectangle(0, 0, 1, pointedOutLine.getHeight()));
            }
        });
    }

    private void rebuild() {
        openedCard = null;
        pointedOutLine = null;
        removeAll();
        stations.forEach(station -> StarMapSystemPane.add(this, card(station), 0));
        revalidate();
        repaint();
    }

    private JComponent card(StarMap.Station station) {
        FoldCard card = new FoldCard(header(station), () -> toggle(station.id()));
        if (station.id() == opened) {
            card.open(details(station));
            openedCard = card;
        }
        return card;
    }

    private TileLine header(StarMap.Station station) {
        StationName name = StationName.of(station.name(), system);
        String count = agents == null || agentsIn(station).isEmpty() ? "" : count(agentsIn(station).size());
        TileLine header = line(station.typeId() == null ? null : EveImage.item(station.typeId()), name.title(),
                joined(Stream.of(name.place(), count)));
        header.setToolTipText(station.name());
        menu(header, item("Set Destination", () -> autopilot.setDestination(station.id(), station.name())),
                item("Add Waypoint", () -> autopilot.addWaypoint(station.id(), station.name())),
                copy(station.name()));
        return header;
    }

    private JComponent details(StarMap.Station station) {
        JPanel details = FoldCard.column();
        JPanel destination = FoldCard.plain(new BorderLayout());
        destination.add(StarMapSystemPane.button("Set Destination to This Station", "bullseye",
                () -> autopilot.setDestination(station.id(), station.name())));
        StarMapSystemPane.add(details, destination, 0);
        StarMap.Owner owner = station.owner();
        if (owner != null) {
            StarMapSystemPane.add(details, line(EveImage.logo(owner.corporationId()), owner.corporation(),
                    owner.faction()), 0);
        }
        if (assets.get(station.id()) > 0) {
            JPanel owned = FoldCard.plain(new BorderLayout(14, 0));
            owned.add(UiColors.mutedLabel("Your assets"), BorderLayout.WEST);
            owned.add(new JLabel(StarMapLook.isk(assets.get(station.id()))), BorderLayout.CENTER);
            StarMapSystemPane.add(details, owned, TileLine.PADDING);
        }
        if (!station.services().isEmpty()) {
            JPanel services = FoldCard.plain(new GridLayout(0, 2, TileLine.GAP, 6));
            station.services().stream().sorted().forEach(service -> services.add(service(service)));
            StarMapSystemPane.add(details, services, TileLine.PADDING);
        }
        List<AgentRow> here = agentsIn(station);
        JPanel title = FoldCard.plain(new BorderLayout());
        title.add(UiColors.mutedLabel(agents == null ? withoutAgents : here.isEmpty() ? "No agents" : "Agents"));
        StarMapSystemPane.add(details, title, TileLine.PADDING);
        here.forEach(agent -> StarMapSystemPane.add(details, agent(agent), 0));
        return details;
    }

    private List<AgentRow> agentsIn(StarMap.Station station) {
        return agents == null ? List.of() : agents.getOrDefault(station.id(), List.of());
    }

    private static String count(int agents) {
        return agents == 1 ? "1 agent" : agents + " agents";
    }

    private static JLabel service(StationService service) {
        String icon = switch (service) {
            case REPAIR -> "wrench";
            case CLONE_BAY -> "dna";
            case REPROCESSING -> "recycle";
            case MANUFACTURING -> "industry";
            case RESEARCH -> "flask";
            case MARKET -> "cart-shopping";
            case FITTING -> "screwdriver-wrench";
            case INSURANCE -> "umbrella";
            case SECURITY_OFFICE -> "shield-halved";
            case LP_STORE -> "star";
            case OFFICES -> "building";
        };
        JLabel label = new JLabel(service.label(), FontAwesome.icon(icon,
                service == StationService.LP_STORE ? "lp-store" : icon, FontAwesome::neutral, 14), JLabel.LEADING);
        label.setIconTextGap(6);
        return label;
    }

    private JComponent agent(AgentRow agent) {
        TileLine line = line(EveImage.portrait(agent.agentId()), agent.agentName(), work(agent));
        JLabel level = Titles.section("L" + agent.level());
        line.add(level, BorderLayout.EAST);
        line.setToolTipText("Level " + agent.level() + ". Double-click to see this agent in Standings > Agents");
        Clicks.twice(line, point -> line.contains(point) ? agent : null,
                clicked -> showInAgents.accept(clicked.agentId()));
        menu(line, item("Show in Agents", () -> showInAgents.accept(agent.agentId())), copy(agent.agentName()));
        if (agent.agentId() == pointedOut) {
            line.fill(Tile.chosen(this));
            pointedOutLine = line;
        } else {
            line.fill(null, Tile.pointedInOpened(this), line);
        }
        return line;
    }

    static String work(AgentRow agent) {
        String type = agent.agentTypeName() == null ? "" : agent.agentTypeName()
                .replaceAll("^Basic|^Generic|Mission|Agent", "").replaceAll("(?<=[a-z])(?=[A-Z])", " ");
        return joined(Stream.of(agent.divisionName() == null ? "" : agent.divisionName(), type,
                agent.isLocator() ? "Locator" : ""));
    }

    private static String joined(Stream<String> parts) {
        return parts.filter(part -> !part.isEmpty()).collect(Collectors.joining("  ·  "));
    }

    private TileLine line(EveImage image, String name, String detail) {
        return new TileLine(icons.liveImage(image, ItemIconService.RENDER_SIZE), name, detail);
    }

    private static JMenuItem copy(String name) {
        return item("Copy Name", () -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(name), null));
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        return item;
    }

    private static void menu(JComponent component, JMenuItem... items) {
        JPopupMenu menu = new JPopupMenu();
        for (JMenuItem item : items) {
            menu.add(item);
        }
        component.setComponentPopupMenu(menu);
    }
}
