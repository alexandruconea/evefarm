package com.evefarm.ui;

import com.evefarm.model.AgentRow;
import com.evefarm.model.StarMap;
import com.evefarm.model.StationService;
import com.evefarm.service.ItemIconService;
import com.evefarm.service.ItemIconService.EveImage;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.LayoutManager;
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
    private static final int EDGE = 2;
    private static final int PADDING = 4;
    private static final int GAP = 8;

    private final ItemIconService icons;
    private final Function<List<Long>, Optional<List<AgentRow>>> agentsAt;
    private final LongConsumer showInAgents;
    private final AtomicInteger reading = new AtomicInteger();
    private String system = "";
    private List<StarMap.Station> stations = List.of();
    private Map<Long, Double> assets = Map.of();
    private Map<Long, List<AgentRow>> agents;
    private String withoutAgents = " ";
    private long opened = NONE;
    private long pointedOut = NONE;
    private boolean bringIntoView;
    private JComponent openedCard;
    private JComponent pointedOutLine;

    StarMapStations(ItemIconService icons, Function<List<Long>, Optional<List<AgentRow>>> agentsAt,
                    LongConsumer showInAgents) {
        this.icons = icons;
        this.agentsAt = agentsAt;
        this.showInAgents = showInAgents;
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
        SwingUtilities.invokeLater(() -> {
            if (openedCard != null && SwingUtilities.getAncestorOfClass(JViewport.class, this) instanceof JViewport
                    viewport) {
                openedCard.scrollRectToVisible(new Rectangle(0, 0, 1,
                        Math.min(openedCard.getHeight(), viewport.getHeight())));
            }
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
        boolean open = station.id() == opened;
        Tile card = new Tile(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(EDGE, EDGE, EDGE, EDGE));
        JComponent header = header(station, open);
        card.fill(open ? Tile.opened(this) : null, open ? Tile.opened(this) : Tile.pointed(this), header);
        Clicks.onCards(header, point -> header.contains(point) ? station.id() : null, this::toggle);
        card.add(header, BorderLayout.NORTH);
        if (open) {
            card.add(details(station), BorderLayout.CENTER);
            openedCard = card;
        }
        return card;
    }

    private JComponent header(StarMap.Station station, boolean open) {
        StationName name = StationName.of(station.name(), system);
        String count = agents == null || agentsIn(station).isEmpty() ? "" : count(agentsIn(station).size());
        JComponent header = line(station.typeId() == null ? null : EveImage.item(station.typeId()), name.title(),
                joined(Stream.of(name.place(), count)));
        header.add(new JLabel(open ? Icons.DROPDOWN : Icons.EXPAND), BorderLayout.EAST);
        header.setToolTipText(station.name());
        header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        menu(header, copy(station.name()));
        return header;
    }

    private JComponent details(StarMap.Station station) {
        JPanel details = new JPanel();
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
        details.setOpaque(false);
        StarMap.Owner owner = station.owner();
        if (owner != null) {
            StarMapSystemPane.add(details, line(EveImage.logo(owner.corporationId()), owner.corporation(),
                    owner.faction()), 0);
        }
        if (assets.get(station.id()) > 0) {
            JPanel owned = plain(new BorderLayout(14, 0));
            owned.add(UiColors.mutedLabel("Your assets"), BorderLayout.WEST);
            owned.add(new JLabel(StarMapLook.isk(assets.get(station.id()))), BorderLayout.CENTER);
            StarMapSystemPane.add(details, owned, PADDING);
        }
        if (!station.services().isEmpty()) {
            JPanel services = plain(new GridLayout(0, 2, GAP, 6));
            station.services().stream().sorted().forEach(service -> services.add(service(service)));
            StarMapSystemPane.add(details, services, PADDING);
        }
        List<AgentRow> here = agentsIn(station);
        JPanel title = plain(new BorderLayout());
        title.add(UiColors.mutedLabel(agents == null ? withoutAgents : here.isEmpty() ? "No agents" : "Agents"));
        StarMapSystemPane.add(details, title, PADDING);
        here.forEach(agent -> StarMapSystemPane.add(details, agent(agent), 0));
        return details;
    }

    private static JPanel plain(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        return panel;
    }

    private List<AgentRow> agentsIn(StarMap.Station station) {
        return agents == null ? List.of() : agents.getOrDefault(station.id(), List.of());
    }

    private static String count(int agents) {
        return agents == 1 ? "1 agent" : agents + " agents";
    }

    private static JLabel service(StationService service) {
        JLabel label = new JLabel(service.label(), FontAwesome.icon(switch (service) {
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
        }, FontAwesome::neutral, 14), JLabel.LEADING);
        label.setIconTextGap(6);
        return label;
    }

    private JComponent agent(AgentRow agent) {
        Tile line = line(EveImage.portrait(agent.agentId()), agent.agentName(), work(agent));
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

    private Tile line(EveImage image, String name, String detail) {
        JPanel texts = new JPanel(new GridLayout(0, 1));
        texts.setOpaque(false);
        JLabel nameLabel = new JLabel(name);
        nameLabel.putClientProperty("html.disable", Boolean.TRUE);
        texts.add(nameLabel);
        if (detail != null && !detail.isEmpty()) {
            JLabel detailLabel = UiColors.mutedLabel(detail);
            detailLabel.putClientProperty("html.disable", Boolean.TRUE);
            texts.add(detailLabel);
        }
        JLabel picture = new JLabel(icons.liveImage(image, ItemIconService.RENDER_SIZE));
        Tile line = new Tile(new BorderLayout(GAP, 0));
        line.setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        line.add(picture, BorderLayout.WEST);
        line.add(texts, BorderLayout.CENTER);
        return line;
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
