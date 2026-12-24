package gg.drak.opencore.aliases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gg.drak.opencore.aliases.AliasLine.Token;
import org.junit.jupiter.api.Test;

/** Lines from CMI's specialized-commands page parse the way CMI reads them. */
class AliasLineTest {
    @Test
    void conditionBeforeAction() {
        AliasLine line = AliasLine.parse("exactitem:coal;160?! asConsole! give [playerName] coal;n{&2Enchanted_Coal} -s");
        assertEquals(2, line.tokens().size());
        Token item = line.tokens().get(0);
        assertEquals("exactitem", item.keyword());
        assertEquals("coal;160", item.value());
        assertTrue(item.tell());
        assertFalse(item.cancel());
        assertEquals("asconsole", line.action());
        assertEquals("give [playerName] coal;n{&2Enchanted_Coal} -s", line.command());
    }

    @Test
    void modifiersInAnyOrder() {
        for (String raw : new String[] {"perm:cmi.testperm@?#! cmi heal [playerName]", "perm:cmi.testperm#@?! cmi heal [playerName]"}) {
            Token perm = AliasLine.parse(raw).tokens().get(0);
            assertEquals("cmi.testperm", perm.value());
            assertTrue(perm.invert() && perm.tell() && perm.cancel());
            assertFalse(perm.stop());
            assertEquals("cmi heal [playerName]", AliasLine.parse(raw).command());
        }
    }

    @Test
    void stopModifierAndAlternatives() {
        Token check = AliasLine.parse("check:$1==null~! msg! [playerName] usage").tokens().get(0);
        assertEquals("$1==null", check.value());
        assertTrue(check.stop());
        assertEquals("$1==join|leave", AliasLine.parse("check:$1==join|leave! say hi").tokens().get(0).value());
    }

    @Test
    void actionBeforeCondition() {
        AliasLine line = AliasLine.parse("asConsole! check:%cmi_random_1_100%<=20! cmi money give [playerName] 100");
        assertEquals("asconsole", line.action());
        assertEquals("%cmi_random_1_100%<=20", line.find("check").value());
        assertEquals("cmi money give [playerName] 100", line.command());
    }

    @Test
    void consoleTarget() {
        AliasLine line = AliasLine.parse("asConsole! ptarget:$1! lp user $1 permission set x");
        assertEquals("$1", line.find("ptarget").value());
        assertEquals("lp user $1 permission set x", line.command());
    }

    @Test
    void delays() {
        AliasLine named = AliasLine.parse("delay! 2 playerlaunch");
        assertTrue(named.has("delay"));
        assertEquals("2 playerlaunch", named.command());
        assertEquals("250", AliasLine.parse("delayMs! 250").command());
        assertTrue(AliasLine.parse("delayMs! 250").has("delayms"));
        assertEquals("playerlaunch", AliasLine.parse("stopdelay:playerlaunch!").find("stopdelay").value());
    }

    @Test
    void statements() {
        AliasLine statement = AliasLine.parse("statement:rich! hasmoney:1000! perm:vip!");
        assertEquals("rich", statement.find("statement").value());
        assertEquals(3, statement.tokens().size());
        Token inverted = AliasLine.parse("if:rich@! msg! [playerName] poor").tokens().get(0);
        assertEquals("rich", inverted.value());
        assertTrue(inverted.invert());
    }

    @Test
    void commandKeepsItsOwnBangs() {
        AliasLine line = AliasLine.parse("msg! Bob hello there!");
        assertEquals("msg", line.action());
        assertEquals("Bob hello there!", line.command());
        AliasLine plain = AliasLine.parse("sudo Ellafied voicechat join tacos Imagine!");
        assertTrue(plain.tokens().isEmpty());
        assertNull(plain.action());
    }

    @Test
    void shortForms() {
        AliasLine console = AliasLine.parse("console:give [playerName] diamond");
        assertEquals("asconsole", console.action());
        assertEquals("give [playerName] diamond", console.command());
        AliasLine message = AliasLine.parse("msg:#00FC88Vote for us!");
        assertEquals(AliasLine.SENDER_MESSAGE, message.action());
        assertEquals("#00FC88Vote for us!", message.command());
    }

    @Test
    void onlyConditionsRejectsActionsAndCommands() {
        assertTrue(AliasLine.parse("perm:vip! hasmoney:500@!").onlyConditions());
        assertFalse(AliasLine.parse("perm:vip! asConsole! say hi").onlyConditions());
        assertFalse(AliasLine.parse("perm:vip! closeinv!").onlyConditions());
        assertFalse(AliasLine.parse("hasmoney:500").onlyConditions());
        assertFalse(AliasLine.parse("").onlyConditions());
    }
}
