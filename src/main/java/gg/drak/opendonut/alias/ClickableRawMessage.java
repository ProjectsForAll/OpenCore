package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.ClickEvent.Action;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ClickableRawMessage {
   private final List<Segment> segments = new ArrayList<>();

   public ClickableRawMessage addText(String text) {
      if (text != null && !text.isEmpty()) {
         this.segments.add(Segment.text(text));
      }
      return this;
   }

   public ClickableRawMessage addHover(String hover) {
      if (!this.segments.isEmpty() && hover != null && !hover.isEmpty()) {
         this.segments.get(this.segments.size() - 1).hover = hover;
      }
      return this;
   }

   public ClickableRawMessage addHover(List<String> hoverLines) {
      if (hoverLines == null || hoverLines.isEmpty()) {
         return this;
      }
      return this.addHover(String.join("\n", hoverLines));
   }

   public ClickableRawMessage addCommand(String command) {
      if (!this.segments.isEmpty() && command != null && !command.isBlank()) {
         this.segments.get(this.segments.size() - 1).command = command.startsWith("/") ? command : "/" + command;
      }
      return this;
   }

   public ClickableRawMessage addSuggestion(String suggestion) {
      if (!this.segments.isEmpty() && suggestion != null && !suggestion.isBlank()) {
         this.segments.get(this.segments.size() - 1).suggestion = suggestion.startsWith("/") ? suggestion : "/" + suggestion;
      }
      return this;
   }

   public void show(CommandSender sender) {
      if (!(sender instanceof Player player) || this.segments.isEmpty()) {
         if (sender != null && !this.segments.isEmpty()) {
            sender.sendMessage(this.plainText());
         }
         return;
      }

      TextComponent root = new TextComponent("");
      for (Segment segment : this.segments) {
         for (BaseComponent component : TextComponent.fromLegacyText(LegacyColors.color(segment.text))) {
            if (segment.hover != null && !segment.hover.isEmpty()) {
               component.setHoverEvent(new HoverEvent(
                  HoverEvent.Action.SHOW_TEXT,
                  TextComponent.fromLegacyText(LegacyColors.color(segment.hover))
               ));
            }
            if (segment.command != null) {
               component.setClickEvent(new ClickEvent(Action.RUN_COMMAND, segment.command));
            } else if (segment.suggestion != null) {
               component.setClickEvent(new ClickEvent(Action.SUGGEST_COMMAND, segment.suggestion));
            }
            root.addExtra(component);
         }
      }
      player.spigot().sendMessage(root);
   }

   public String plainText() {
      StringBuilder builder = new StringBuilder();
      for (Segment segment : this.segments) {
         builder.append(LegacyColors.color(segment.text));
      }
      return builder.toString();
   }

   private static final class Segment {
      private final String text;
      private String hover;
      private String command;
      private String suggestion;

      private Segment(String text) {
         this.text = text;
      }

      private static Segment text(String value) {
         return new Segment(value);
      }
   }
}
