package gg.drak.opendonut.cmi;

import gg.drak.opendonut.cmi.CmiHomesRepository.CmiPlayerHomes;
import java.util.Optional;
import java.util.UUID;

public final class CmiHomesService {
   private final CmiHomesRepository repository;

   public CmiHomesService(CmiHomesRepository repository) {
      this.repository = repository;
   }

   public boolean isDatabaseAvailable() {
      return repository.isAvailable();
   }

   public boolean isAvailable() {
      return CmiApiHomesProvider.isAvailable() || repository.isAvailable();
   }

   public Optional<CmiPlayerHomes> resolveHomes(UUID uuid) {
      Optional<CmiPlayerHomes> fromApi = CmiApiHomesProvider.resolve(uuid);
      if (fromApi.isPresent()) {
         return fromApi;
      }
      return repository.findByUuid(uuid);
   }

   public Optional<CmiPlayerHomes> resolveHomes(String playerName) {
      Optional<CmiPlayerHomes> fromApi = CmiApiHomesProvider.resolve(playerName);
      if (fromApi.isPresent()) {
         return fromApi;
      }
      return repository.findByUsername(playerName);
   }
}
