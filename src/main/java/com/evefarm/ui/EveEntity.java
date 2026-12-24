package com.evefarm.ui;

import com.evefarm.model.Party;
import com.evefarm.service.ItemIconService.EveImage;
import com.evefarm.service.StandingService;

record EveEntity(String name, Kind kind, Long id) implements Comparable<EveEntity> {

    static final EveEntity NONE = new EveEntity(null, Kind.OTHER, null);

    enum Kind {
        CHARACTER, AGENT, CORPORATION, ALLIANCE, FACTION, ITEM, BLUEPRINT, BLUEPRINT_COPY, OTHER;

        static Kind ofStanding(String fromType) {
            if (StandingService.FACTION.equals(fromType)) {
                return FACTION;
            }
            return StandingService.CORPORATION.equals(fromType) ? CORPORATION : AGENT;
        }

        static Kind ofCategory(String category) {
            if (category == null) {
                return OTHER;
            }
            return switch (category) {
                case "character" -> CHARACTER;
                case "corporation" -> CORPORATION;
                case "alliance" -> ALLIANCE;
                case "faction" -> FACTION;
                default -> OTHER;
            };
        }
    }

    static EveEntity owner(String name, long id, boolean corporation) {
        return corporation ? corporation(name, id) : character(name, id);
    }

    static EveEntity character(String name, long characterId) {
        return new EveEntity(name, Kind.CHARACTER, characterId);
    }

    static EveEntity corporation(String name, long corporationId) {
        return new EveEntity(name, Kind.CORPORATION, corporationId);
    }

    static EveEntity party(Party party) {
        return new EveEntity(party.name(), Kind.ofCategory(party.category()), party.id());
    }

    static EveEntity item(String name, long typeId) {
        return new EveEntity(name, Kind.ITEM, typeId);
    }

    static EveEntity blueprint(String name, long typeId, boolean copy) {
        return new EveEntity(name, copy ? Kind.BLUEPRINT_COPY : Kind.BLUEPRINT, typeId);
    }

    boolean linked() {
        return id != null && name != null && !name.isBlank();
    }

    EveImage image() {
        if (id == null) {
            return null;
        }
        return switch (kind) {
            case CHARACTER, AGENT -> EveImage.portrait(id);
            case CORPORATION, FACTION -> EveImage.logo(id);
            case ALLIANCE -> EveImage.allianceLogo(id);
            case ITEM -> EveImage.item(id);
            case BLUEPRINT -> EveImage.blueprint(id, false);
            case BLUEPRINT_COPY -> EveImage.blueprint(id, true);
            case OTHER -> null;
        };
    }

    @Override
    public int compareTo(EveEntity other) {
        return String.CASE_INSENSITIVE_ORDER.compare(toString(), other.toString());
    }

    @Override
    public String toString() {
        return name == null ? "" : name;
    }
}
