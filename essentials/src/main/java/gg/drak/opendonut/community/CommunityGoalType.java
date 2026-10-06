package gg.drak.opendonut.community;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * What a community goal counts. {@link #MINING} scores broken blocks, {@link #KILLING}
 * scores killed entities, and {@link #BOTH} scores either. The target key ({@code block}
 * or {@code entity}) doubles as the catch-all rule for every target of that kind.
 */
@RequiredArgsConstructor
public enum CommunityGoalType {
    MINING("block", "blocks"),
    KILLING("entity", "entities"),
    BOTH("target", "targets");

    @Getter
    private final String targetKey;
    @Getter
    private final String targetLabel;

    /** Whether a goal of this type counts {@code activity} ({@link #MINING} or {@link #KILLING}). */
    public boolean supports(CommunityGoalType activity) {
        return switch (activity) {
            case MINING -> this == MINING || this == BOTH;
            case KILLING -> this == KILLING || this == BOTH;
            case BOTH -> false;
        };
    }

    /** {@code mining}/{@code block}/{@code blocks} or {@code killing}/{@code kill}/{@code entity}/{@code entities}. */
    public static CommunityGoalType parseActivity(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "mining", "block", "blocks" -> MINING;
            case "killing", "kill", "entity", "entities" -> KILLING;
            default -> null;
        };
    }

    public static CommunityGoalType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
