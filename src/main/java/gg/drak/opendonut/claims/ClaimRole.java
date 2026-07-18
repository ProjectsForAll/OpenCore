package gg.drak.opendonut.claims;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public final class ClaimRole {
   public static final String OWNER_ID = "owner";
   public static final String ADMIN_ID = "admin";
   public static final String MEMBER_ID = "member";
   public static final String VISITOR_ID = "visitor";

   private final String id;
   private final String teamName;
   private final String name;
   private final int weight;
   private final Set<ClaimFlag> flags;

   public ClaimRole(String id, String teamName, String name, int weight, Set<ClaimFlag> flags) {
      this.id = id;
      this.teamName = teamName;
      this.name = name;
      this.weight = weight;
      this.flags = Collections.unmodifiableSet(EnumSet.copyOf(flags));
   }

   public String getId() {
      return this.id;
   }

   public String getTeamName() {
      return this.teamName;
   }

   public String getName() {
      return this.name;
   }

   public int getWeight() {
      return this.weight;
   }

   public Set<ClaimFlag> getFlags() {
      return this.flags;
   }

   public boolean hasFlag(ClaimFlag flag) {
      return this.flags.contains(flag);
   }

   public static ClaimRole owner(String teamName) {
      return new ClaimRole(OWNER_ID, teamName, "Owner", 100, EnumSet.allOf(ClaimFlag.class));
   }

   public static ClaimRole admin(String teamName) {
      EnumSet<ClaimFlag> flags = EnumSet.allOf(ClaimFlag.class);
      flags.remove(ClaimFlag.EDIT_SETTINGS);
      return new ClaimRole(ADMIN_ID, teamName, "Admin", 80, flags);
   }

   public static ClaimRole member(String teamName) {
      return new ClaimRole(
         MEMBER_ID,
         teamName,
         "Member",
         50,
         EnumSet.of(
            ClaimFlag.BLOCK_BREAK,
            ClaimFlag.BLOCK_PLACE,
            ClaimFlag.INTERACT,
            ClaimFlag.CONTAINER,
            ClaimFlag.DOOR,
            ClaimFlag.ATTACK_MONSTER,
            ClaimFlag.CLAIM,
            ClaimFlag.UNCLAIM,
            ClaimFlag.ENTER,
            ClaimFlag.FLY
         )
      );
   }

   public static ClaimRole visitor(String teamName) {
      return new ClaimRole(VISITOR_ID, teamName, "Visitor", 10, EnumSet.of(ClaimFlag.ENTER));
   }
}
