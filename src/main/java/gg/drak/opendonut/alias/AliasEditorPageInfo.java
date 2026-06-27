package gg.drak.opendonut.alias;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class AliasEditorPageInfo {
   private static final int PER_PAGE = 10;

   private final int totalEntries;
   private final int totalPages;
   private final int start;
   private final int end;
   private final int currentPage;
   private int currentEntry;

   AliasEditorPageInfo(int totalEntries, int currentPage) {
      this.totalEntries = totalEntries;
      this.currentPage = Math.max(1, currentPage);
      this.start = (this.currentPage - 1) * PER_PAGE;
      this.end = Math.min(this.start + PER_PAGE - 1, Math.max(0, totalEntries - 1));
      this.totalPages = totalEntries <= 0 ? 1 : (int) Math.ceil((double) totalEntries / PER_PAGE);
   }

   boolean isEntryOk() {
      int index = this.currentEntry++;
      return index >= this.start && index <= this.end;
   }

   int getStart() {
      return this.start;
   }

   int getTotalPages() {
      return this.totalPages;
   }

   int getCurrentPage() {
      return this.currentPage;
   }

   int getTotalEntries() {
      return this.totalEntries;
   }

   void showPagination(Player player) {
      if (this.totalPages <= 1) {
         return;
      }

      int nextPage = this.currentPage < this.totalPages ? this.currentPage + 1 : 1;
      int prevPage = this.currentPage > 1 ? this.currentPage - 1 : this.totalPages;

      ClickableRawMessage message = new ClickableRawMessage();
      message
         .addText(AliasEditorMessages.prevPage(this.currentPage > 1))
         .addHover(this.currentPage > 1 ? AliasEditorMessages.click() : AliasEditorMessages.click())
         .addCommand(AliasEditorMessages.commandRoot() + " " + prevPage);
      message
         .addText(AliasEditorMessages.pageCount(this.currentPage, this.totalPages))
         .addHover(AliasEditorMessages.pageCountHover(this.totalEntries));
      message
         .addText(AliasEditorMessages.nextPage(this.currentPage < this.totalPages))
         .addHover(this.currentPage < this.totalPages ? AliasEditorMessages.click() : AliasEditorMessages.click())
         .addCommand(AliasEditorMessages.commandRoot() + " " + nextPage);
      message.show(player);
   }
}
