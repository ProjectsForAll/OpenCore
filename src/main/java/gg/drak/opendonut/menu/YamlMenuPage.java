package gg.drak.opendonut.menu;

import java.util.LinkedHashMap;
import java.util.Map;

public record YamlMenuPage(
   String id,
   String title,
   int size,
   Map<String, YamlMenuItem> items
) {
   public static YamlMenuPage empty(String id) {
      return new YamlMenuPage(id, id, 27, new LinkedHashMap<>());
   }
}
