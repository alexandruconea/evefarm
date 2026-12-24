package com.evefarm.ui.filter;

import com.evefarm.model.AbyssFleet;
import com.evefarm.model.AbyssTier;
import com.evefarm.ui.column.CellNumber;
import com.evefarm.ui.filter.FilterCondition.Operator;
import com.evefarm.util.TypedNumber;

import javax.swing.Icon;
import javax.swing.RowFilter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ConditionMatcher {

    private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern UNIT =
            Pattern.compile("(?i)\\s*(?:%|m3|jumps?|isk/lp|lp|sp|runs?|units?|days?)\\s*$");
    private static final Pattern ONE_NUMBER = Pattern.compile("\\D*?([+-]?\\d(?:[\\d.,\\s]*\\d)?)\\D*");
    private static final Pattern TIME_PART = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*"
            + "(d(?:ays?)?|h(?:ours?|rs?)?|m(?:in(?:ute)?s?)?|s(?:ec(?:ond)?s?)?)(?![a-z])\\s*");
    private static final Map<String, CellNumber> ABYSS_LABELS = abyssLabels();

    private final Operator operator;
    private final boolean anyColumn;
    private final int column;
    private final String typed;
    private final String typedLowerCase;
    private final Double amount;
    private final Double number;
    private final Double seconds;

    ConditionMatcher(FilterCondition condition, List<String> columnNames) {
        operator = condition.getOperator();
        anyColumn = FilterCondition.ALL_COLUMNS.equals(condition.getColumn());
        column = columnNames.indexOf(condition.getColumn());
        typed = condition.getValue();
        typedLowerCase = typed.toLowerCase(Locale.ROOT);
        amount = TypedNumber.amount(UNIT.matcher(typed).replaceFirst(""));
        number = amount != null || anyColumn ? amount : onlyNumberIn(typed);
        seconds = typedSeconds(typedLowerCase.strip());
    }

    boolean matches(RowFilter.Entry<?, ?> entry) {
        if (!anyColumn) {
            return column < 0 || matchesCell(entry.getValue(column));
        }
        boolean negated = operator == Operator.NOT_EQUALS;
        for (int i = 0; i < entry.getValueCount(); i++) {
            if (matchesCell(entry.getValue(i)) != negated) {
                return !negated;
            }
        }
        return negated;
    }

    private boolean matchesCell(Object cell) {
        return switch (operator) {
            case CONTAINS -> text(cell).toLowerCase(Locale.ROOT).contains(typedLowerCase);
            case STARTS_WITH -> text(cell).toLowerCase(Locale.ROOT).startsWith(typedLowerCase);
            case ENDS_WITH -> text(cell).toLowerCase(Locale.ROOT).endsWith(typedLowerCase);
            case EQUALS -> isEqual(cell);
            case NOT_EQUALS -> !isEqual(cell);
            case GREATER_THAN -> compare(cell).orElse(0) > 0;
            case LESS_THAN -> compare(cell).orElse(0) < 0;
        };
    }

    private boolean isEqual(Object cell) {
        return text(cell).equalsIgnoreCase(typed)
                || (number != null || seconds != null) && compare(cell).orElse(1) == 0;
    }

    private OptionalInt compare(Object cell) {
        CellNumber shown = CellNumber.of(cell);
        String text = shown == null ? text(cell) : "";
        if (shown == null) {
            shown = ABYSS_LABELS.get(text);
        }
        if (shown != null) {
            Double wanted = shown.time() ? seconds : number;
            if (wanted == null) {
                return OptionalInt.empty();
            }
            return OptionalInt.of(shown.value() == wanted ? 0 : Double.compare(shown.value(), wanted));
        }
        boolean asText = !text.isBlank() && (amount == null || DATE.matcher(text).lookingAt());
        return asText ? OptionalInt.of(text.compareToIgnoreCase(typed)) : OptionalInt.empty();
    }

    private static String text(Object cell) {
        return cell == null || cell instanceof Icon ? "" : cell.toString();
    }

    static String name(Object cell) {
        String text = text(cell);
        return CellNumber.of(cell) != null || DATE.matcher(text).lookingAt() ? "" : text;
    }

    private static Double onlyNumberIn(String typed) {
        Matcher number = ONE_NUMBER.matcher(typed);
        return number.matches() ? TypedNumber.amount(number.group(1)) : null;
    }

    private static Double typedSeconds(String typed) {
        CellNumber asShown = CellNumber.of(typed);
        if (asShown != null && asShown.time()) {
            return asShown.value();
        }
        double total = 0;
        int end = 0;
        Matcher part = TIME_PART.matcher(typed);
        while (part.find() && part.start() == end) {
            total += Double.parseDouble(part.group(1).replace(',', '.')) * switch (part.group(2).charAt(0)) {
                case 'd' -> 86_400;
                case 'h' -> 3_600;
                case 'm' -> 60;
                default -> 1;
            };
            end = part.end();
        }
        if (end > 0) {
            return end == typed.length() ? total : null;
        }
        Double minutes = TypedNumber.amount(typed);
        return minutes == null ? null : minutes * 60;
    }

    private static Map<String, CellNumber> abyssLabels() {
        Map<String, CellNumber> labels = new HashMap<>();
        for (AbyssTier tier : AbyssTier.values()) {
            labels.put(tier.toString(), new CellNumber(tier.level(), false));
        }
        for (AbyssFleet fleet : AbyssFleet.values()) {
            labels.put(fleet.toString(), new CellNumber(AbyssFleet.shipsOf(fleet), false));
        }
        return Map.copyOf(labels);
    }
}
