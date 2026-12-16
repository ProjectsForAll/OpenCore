package gg.drak.opencore.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import gg.drak.opencore.util.Text;
import java.util.Set;
import java.util.TreeSet;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class ChatPingsTest {
    private final Set<String> pinged = new TreeSet<>();

    private String highlight(Component message) {
        ChatPings<String> pings = new ChatPings<>();
        pings.add("Steve", "steve");
        pings.add("Steve Jr", "junior");
        pings.add("Mr. Fox", "fox");
        pings.add("item", "item");
        return Text.legacy(pings.highlight(message, "&a&o%name%", "[item]", pinged));
    }

    @Test
    void highlightsNameInAnyCaseAndLeavesTheRestPlain() {
        assertEquals("hi §a§oSteve§r, you there?", highlight(Component.text("hi sTEVE, you there?")));
        assertEquals(Set.of("steve"), pinged);
    }

    @Test
    void ignoresNamesInsideWords() {
        assertEquals("Steven _Steve", highlight(Component.text("Steven _Steve")));
        assertEquals(Set.of(), pinged);
    }

    @Test
    void longestNameWins() {
        assertEquals("§a§oSteve Jr§r and §a§oMr. Fox", highlight(Component.text("steve jr and mr. fox")));
        assertEquals(Set.of("junior", "fox"), pinged);
    }

    @Test
    void messageColoursContinueAfterTheName() {
        assertEquals("§chi §a§oSteve§c bye", highlight(Text.component("&chi Steve bye")));
        assertEquals("§a§oSteve§c§l bye", highlight(Text.component("<red>Steve<bold> bye</bold></red>")));
    }

    @Test
    void typedCodesStayLiteral() {
        assertEquals("&l §a§oSteve§r <red>x", highlight(Component.text("&l Steve <red>x")));
    }

    @Test
    void itemPlaceholderIsNotAName() {
        assertEquals("[item] §a§oitem", highlight(Component.text("[item] item")));
    }
}
