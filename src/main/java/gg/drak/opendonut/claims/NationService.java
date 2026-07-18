package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NationService {
   private static NationService instance;

   private final ClaimsRepository repository;
   private final ConcurrentHashMap<String, ClaimsRepository.NationRecord> nationCache = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, String> teamNationCache = new ConcurrentHashMap<>();

   public NationService(ClaimsRepository repository) {
      this.repository = repository;
      this.reload();
      instance = this;
   }

   public static NationService getInstance() {
      return instance;
   }

   public void reload() {
      this.nationCache.clear();
      this.teamNationCache.clear();
      for (ClaimsRepository.NationRecord nation : this.repository.loadNations()) {
         this.nationCache.put(nation.name().toLowerCase(), nation);
         for (String team : this.repository.loadNationTeams(nation.name())) {
            this.teamNationCache.put(team.toLowerCase(), nation.name());
         }
      }
   }

   public boolean createNation(String name, ITeam capitalTeam, UUID leader) {
      if (this.nationCache.containsKey(name.toLowerCase())) {
         return false;
      }
      if (this.teamNationCache.containsKey(capitalTeam.getName().toLowerCase())) {
         return false;
      }
      if (!this.repository.createNation(name, capitalTeam.getName(), leader)) {
         return false;
      }
      ClaimsRepository.NationRecord record = new ClaimsRepository.NationRecord(name, capitalTeam.getName(), leader);
      this.nationCache.put(name.toLowerCase(), record);
      this.repository.addNationMember(name, capitalTeam.getName());
      this.teamNationCache.put(capitalTeam.getName().toLowerCase(), name);
      return true;
   }

   public boolean inviteTeam(String nationName, String teamName) {
      ClaimsRepository.NationRecord nation = this.nationCache.get(nationName.toLowerCase());
      if (nation == null) {
         return false;
      }
      if (this.teamNationCache.containsKey(teamName.toLowerCase())) {
         return false;
      }
      this.repository.addNationMember(nation.name(), teamName);
      this.teamNationCache.put(teamName.toLowerCase(), nation.name());
      return true;
   }

   public boolean leaveNation(String teamName) {
      Optional<String> nationOpt = Optional.ofNullable(this.teamNationCache.get(teamName.toLowerCase()));
      if (nationOpt.isEmpty()) {
         return false;
      }
      String nation = nationOpt.get();
      ClaimsRepository.NationRecord record = this.nationCache.get(nation.toLowerCase());
      if (record != null && record.capitalTeam().equalsIgnoreCase(teamName)) {
         return false;
      }
      this.repository.removeNationMember(nation, teamName);
      this.teamNationCache.remove(teamName.toLowerCase());
      return true;
   }

   public List<ClaimsRepository.NationRecord> listNations() {
      return List.copyOf(this.nationCache.values());
   }

   public Optional<ClaimsRepository.NationRecord> findNation(String name) {
      return Optional.ofNullable(this.nationCache.get(name.toLowerCase()));
   }

   public Optional<ClaimsRepository.NationRecord> findNationByTeam(String teamName) {
      String nationName = this.teamNationCache.get(teamName.toLowerCase());
      if (nationName == null) {
         return Optional.empty();
      }
      return this.findNation(nationName);
   }

   public List<String> getNationTeams(String nationName) {
      return this.repository.loadNationTeams(nationName);
   }
}
