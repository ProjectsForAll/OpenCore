package gg.drak.opendonut.alias;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CustomAlias {
   private final String name;
   private final String permission;
   private final List<String> tabCompletes;
   private final boolean addTab;
   private final List<Branch> branches;

   public CustomAlias(String name, String permission, List<String> tabCompletes, boolean addTab, List<Branch> branches) {
      this.name = name;
      this.permission = permission;
      this.tabCompletes = tabCompletes == null ? List.of() : List.copyOf(tabCompletes);
      this.addTab = addTab;
      this.branches = branches == null ? List.of() : List.copyOf(branches);
   }

   public String name() {
      return this.name;
   }

   public String permission() {
      return this.permission;
   }

   public List<String> tabCompletes() {
      return this.tabCompletes;
   }

   public boolean addTab() {
      return this.addTab;
   }

   public List<Branch> branches() {
      return this.branches;
   }

   public List<String> commandsForTab() {
      for (Branch branch : this.branches) {
         if (!branch.commands().isEmpty()) {
            return branch.commands();
         }
      }
      return List.of();
   }

   public List<String> resolveBranchCommands(String[] args) {
      String firstArg = args.length > 0 ? args[0] : null;
      List<String> fallback = null;
      List<String> defaultBranch = null;

      for (Branch branch : this.branches) {
         if ("?".equals(branch.matchKey())) {
            fallback = branch.commands();
            continue;
         }
         if (branch.matchKey() == null || branch.matchKey().isEmpty()) {
            defaultBranch = branch.commands();
            continue;
         }
         if (branch.matchKey().equalsIgnoreCase(firstArg)) {
            return branch.commands();
         }
      }

      if (fallback != null) {
         return fallback;
      }
      return defaultBranch == null ? List.of() : defaultBranch;
   }

   public record Branch(String matchKey, List<String> commands) {
      public Branch {
         commands = commands == null ? List.of() : List.copyOf(commands);
      }

      public boolean matches(String firstArg) {
         if ("?".equals(this.matchKey)) {
            return true;
         }
         if (this.matchKey == null || this.matchKey.isEmpty()) {
            return firstArg == null || firstArg.isEmpty();
         }
         return this.matchKey.equalsIgnoreCase(firstArg);
      }
   }

   public static Builder builder(String name) {
      return new Builder(name);
   }

   public static final class Builder {
      private final String name;
      private String permission;
      private final List<String> tabCompletes = new ArrayList<>();
      private boolean addTab;
      private final List<Branch> branches = new ArrayList<>();

      private Builder(String name) {
         this.name = name;
      }

      public Builder permission(String permission) {
         this.permission = permission;
         return this;
      }

      public Builder tabCompletes(List<String> tabCompletes) {
         this.tabCompletes.clear();
         if (tabCompletes != null) {
            this.tabCompletes.addAll(tabCompletes);
         }
         return this;
      }

      public Builder addTab(boolean addTab) {
         this.addTab = addTab;
         return this;
      }

      public Builder branches(List<Branch> branches) {
         this.branches.clear();
         if (branches != null) {
            this.branches.addAll(branches);
         }
         return this;
      }

      public CustomAlias build() {
         return new CustomAlias(this.name, this.permission, this.tabCompletes, this.addTab, this.branches);
      }
   }

   public static List<Branch> defaultBranch(List<String> commands) {
      return List.of(new Branch("", commands));
   }

   public static List<String> copyCommands(List<String> commands) {
      return commands == null ? Collections.emptyList() : new ArrayList<>(commands);
   }
}
