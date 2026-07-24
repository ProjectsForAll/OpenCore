package gg.drak.opendonut.gui.bou;

import host.plas.bou.BetterPlugin;
import host.plas.bou.gui.BetterPluginMenuBuilder;
import host.plas.bou.gui.screens.ScreenInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * BOU {@code /boup menu OpenDonut} entry point — builds {@link OpenDonutPluginMenu}.
 */
public final class OpenDonutPluginMenuBuilder implements BetterPluginMenuBuilder {
   @Override
   public ScreenInstance build(@NotNull Player player, @NotNull BetterPlugin plugin) {
      return new OpenDonutPluginMenu(player, plugin);
   }
}
