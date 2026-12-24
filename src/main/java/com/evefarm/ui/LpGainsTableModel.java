package com.evefarm.ui;

import com.evefarm.model.LpGain;
import com.evefarm.ui.column.ColumnDef;
import com.evefarm.ui.column.ColumnTableModel;
import com.evefarm.util.DateUtil;
import com.evefarm.util.Text;

import java.util.List;

public final class LpGainsTableModel extends ColumnTableModel<LpGain> {

    private static final List<ColumnDef<LpGain>> COLUMNS = List.of(
            new ColumnDef<>("seenAt", "Seen At", String.class, r -> DateUtil.format(r.seenAt()),
                    "When Isolated Tech read the LP and saw that it had gone up, in your local time"),
            new ColumnDef<>("character", "Character", EveEntity.class,
                    r -> EveEntity.character(r.characterName(), r.characterId()),
                    "The character who earned the LP"),
            new ColumnDef<>("corporation", "Corporation", EveEntity.class,
                    r -> EveEntity.corporation(r.corporationName(), r.corporationId()),
                    "The corporation the LP is with"),
            new ColumnDef<>("lp", "LP Earned", String.class, r -> Text.count(r.points()),
                    "How much the LP went up since Isolated Tech read it before"),
            new ColumnDef<>("since", "Since", String.class, r -> DateUtil.format(r.since()),
                    "When Isolated Tech read the LP before: it was earned between this time and Seen At. Empty when "
                            + "that isn't known")
    );

    public LpGainsTableModel() {
        super(COLUMNS);
    }
}
