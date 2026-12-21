package gg.drak.opencore.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** {@link Messages#shielded} against a filler that blanks {@code %player%}, as PlaceholderAPI can. */
class MessagesTest {
    private static String fill(String text) {
        return text.replace("%player%", "").replace("%server_name%", "Lobby");
    }

    @Test
    void namedPlaceholdersSurviveTheFiller() {
        assertEquals("#%position% %player% on Lobby",
                Messages.shielded("#%position% %player% on %server_name%", MessagesTest::fill, "position", 1, "player", "Steve"));
    }

    @Test
    void otherPlaceholdersReachTheFiller() {
        assertEquals("Hi  on Lobby", Messages.shielded("Hi %player% on %server_name%", MessagesTest::fill));
    }
}
