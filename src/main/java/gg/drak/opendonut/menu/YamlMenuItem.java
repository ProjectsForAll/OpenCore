package gg.drak.opendonut.menu;

import java.util.List;

public record YamlMenuItem(
   String key,
   String material,
   int slot,
   int amount,
   String name,
   List<String> lore,
   String leatherColor,
   String action,
   String menu,
   String url,
   String command,
   String message,
   List<String> messages
) {
}
