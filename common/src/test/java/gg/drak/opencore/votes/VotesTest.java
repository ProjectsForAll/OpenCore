package gg.drak.opencore.votes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class VotesTest {
    private static VoteReward parse(String type, String value, Object count) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("type", type);
        yaml.set("value", value);
        yaml.set("count", count);
        return VoteReward.parse(yaml);
    }

    @Test
    void readsRewards() {
        assertEquals(new VoteReward(VoteReward.Type.COMMAND_PLAYER, "spawn", 1, true), parse("COMMAND_PLAYER", "spawn", 1));
        assertEquals(VoteReward.Type.COMMAND_CONSOLE, parse("COMMAND_CONSOLE", "say hi", 1).type());
        assertEquals(new VoteReward(VoteReward.Type.COMMAND_CONSOLE, "give %voter% diamond 1", 2, true),
                parse("command", "give %voter% diamond 1", 2));
        assertEquals(new VoteReward(VoteReward.Type.EXP, "", 100, true), parse("EXP", null, 100));
        assertEquals(new VoteReward(VoteReward.Type.VALUE, "MONEY", 0.5, true), parse("VALUE", "MONEY", 0.5));
        assertEquals(1, parse("VALUE", "GEMS", null).count());
    }

    @Test
    void onlyConsoleCommandsRunWithoutTheVoter() {
        assertFalse(offlineReward("COMMAND_CONSOLE", true).immediate());
        assertTrue(offlineReward("COMMAND_CONSOLE", false).immediate());
        assertTrue(offlineReward("COMMAND", false).immediate());
        assertFalse(offlineReward("COMMAND_PLAYER", false).immediate());
        assertFalse(offlineReward("ITEM", false).immediate());
    }

    private static VoteReward offlineReward(String type, boolean requireOnline) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("type", type);
        yaml.set("value", "%voter%");
        yaml.set("require-online", requireOnline);
        return VoteReward.parse(yaml);
    }

    @Test
    void rejectsBrokenRewards() {
        assertThrows(IllegalArgumentException.class, () -> parse("POTION", "x", 1));
        assertThrows(IllegalArgumentException.class, () -> parse("COMMAND", null, 1));
        assertThrows(IllegalArgumentException.class, () -> parse("COMMAND", "say hi", 0));
        assertThrows(IllegalArgumentException.class, () -> parse("VALUE", "RUBIES", 1));
    }

    @Test
    void missingKeysDoNotComeFromTheBundledReward() {
        YamlConfiguration defaults = new YamlConfiguration();
        defaults.set("0.value", "bundled");
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("0.type", "COMMAND");
        yaml.setDefaults(defaults);
        assertThrows(IllegalArgumentException.class, () -> VoteReward.parse(yaml.getConfigurationSection("0")));
    }

    @Test
    void onlyWebAddressesAreClickable() {
        assertEquals("https://tsmp.lol/vote", VotesModule.url("https://tsmp.lol/vote"));
        assertEquals("https://tsmp.lol/vote", VotesModule.url(" tsmp.lol/vote "));
        assertNull(VotesModule.url("not a link"));
        assertNull(VotesModule.url("file:///etc/passwd"));
        assertNull(VotesModule.url(""));
    }

    @Test
    void countsVotersBackFromTheLatest() {
        List<String> voters = List.of("First", "Second", "Third");
        assertEquals("Third", VoteHistory.ago(voters, "1"));
        assertEquals("First", VoteHistory.ago(voters, "3"));
        assertEquals("First", VoteHistory.ago(voters, "100"));
        assertEquals("First", VoteHistory.ago(voters, "99999999999999999999"));
        assertEquals("Third", VoteHistory.ago(voters, "0"));
        assertEquals("", VoteHistory.ago(List.of(), "5"));
        assertNull(VoteHistory.ago(voters, "x"));
    }

    @Test
    void namesCurrencies() {
        assertEquals(VoteCurrency.VOTE_TOKENS, VoteCurrency.parse("vote_tokens"));
        assertEquals(VoteCurrency.VOTE_TOKENS, VoteCurrency.parse("Vote Credits"));
        assertEquals(VoteCurrency.CREDITS, VoteCurrency.parse("CREDITS"));
        assertNull(VoteCurrency.parse("RUBIES"));
    }

    @Test
    void onlyAcceptsNamesThatAreSafeInCommands() {
        assertTrue(VotesModule.validUsername("Steve_123"));
        assertTrue(VotesModule.validUsername(".BedrockSteve"));
        assertFalse(VotesModule.validUsername(""));
        assertFalse(VotesModule.validUsername("@a"));
        assertFalse(VotesModule.validUsername("Steve netherite_block 64"));
        assertFalse(VotesModule.validUsername("Steve\nop Steve"));
    }

    @Test
    void cleansServiceNames() {
        assertEquals("minecraft-mp.com", VotesModule.cleanService("minecraft-mp.com"));
        assertEquals("a", VotesModule.cleanService("%a%\n"));
        assertEquals("unknown", VotesModule.cleanService(null));
    }
}
