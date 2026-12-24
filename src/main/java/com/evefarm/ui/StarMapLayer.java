package com.evefarm.ui;

enum StarMapLayer {
    SECURITY("Security", "The security status of each system", "Regions"),
    SOVEREIGNTY("Sovereignty", "Who holds each system", "Who holds the most"),
    JUMPS("Ship jumps", "Ships that jumped into each system in the last hour",
            "The busiest systems"),
    SHIP_KILLS("Ship and pod kills", "Ships and capsules of players lost in each system in the last hour",
            "The most dangerous systems"),
    NPC_KILLS("NPC kills", "NPCs killed in each system in the last hour", "The most NPCs killed"),
    INCURSIONS("Incursions", "The systems under a Sansha incursion", "Incursions now"),
    WARFARE("Faction warfare", "Who occupies each faction warfare system and how contested it is",
            "The most contested systems"),
    MY_ASSETS("My assets", "What your characters and corporations own in each system",
            "Where you own the most"),
    MY_NPC_KILLS("My NPC kills", "The NPCs your characters killed in each system, from your Gamelogs",
            "Where you killed the most");

    private final String label;
    private final String description;
    private final String rankingTitle;

    StarMapLayer(String label, String description, String rankingTitle) {
        this.label = label;
        this.description = description;
        this.rankingTitle = rankingTitle;
    }

    String description() {
        return description;
    }

    String rankingTitle() {
        return rankingTitle;
    }

    @Override
    public String toString() {
        return label;
    }
}
