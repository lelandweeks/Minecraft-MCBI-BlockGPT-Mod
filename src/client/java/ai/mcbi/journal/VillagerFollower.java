package ai.mcbi.journal;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;

// Follows the villagers with recorded trades while they are loaded, to tell where each was last
// seen and which are gone. A villager turned into a zombie and cured is a new one: the game's
// Mob.convertTo makes a new entity, with an id of its own. Client thread only.
final class VillagerFollower {
  // Set by the game.
  private static final int CHUNK_SIZE = 16;

  // Chosen: more than a zombie villager walks between two checks.
  private static final int INFECTED_DISTANCE = 8;

  // Chosen: twice the second between two checks, for one that comes late.
  private static final int JUST_APPEARED_TICKS = 2 * 20;

  private final MissingVillagers missing = new MissingVillagers();
  // The loaded villagers with recorded trades, by id. The game keeps the last position and health
  // of one it has unloaded.
  private final Map<String, Villager> following = new HashMap<>();

  void forgetWorld() {
    missing.clear();
    following.clear();
  }

  // For a moment in which check does not run, as while the game is paused or loading.
  void stopWaiting() {
    missing.clear();
  }

  // At most once a second. recorded is JournalStore.villagerPlaces.
  List<VillagerSighting> check(
      ClientLevel level, LocalPlayer player, Map<String, LastPlace> recorded) {
    keepRecorded(recorded);
    final Map<String, Villager> loaded = findLoaded(level, recorded);
    final Map<String, Villager> unloaded = new HashMap<>(following);
    unloaded.values().removeAll(loaded.values());
    final List<VillagerSighting> sightings = new ArrayList<>();
    for (String villagerId : takeInfected(level, unloaded)) {
      sightings.add(gone(villagerId, recorded));
    }
    sightings.addAll(leave(unloaded, recorded));
    following.clear();
    following.putAll(loaded);
    loaded.forEach((villagerId, villager) -> {
      if (recorded.get(villagerId).isGone() && !villager.isDeadOrDying()) {
        sightings.add(seen(villagerId, villager, recorded));
      }
    });
    final Set<String> absent = findAbsent(level, player, recorded, loaded.keySet());
    for (String villagerId : missing.take(absent, System.nanoTime())) {
      sightings.add(gone(villagerId, recorded));
    }
    return sightings;
  }

  // As the player leaves the world.
  List<VillagerSighting> takeAll(Map<String, LastPlace> recorded) {
    keepRecorded(recorded);
    final List<VillagerSighting> sightings = leave(following, recorded);
    forgetWorld();
    return sightings;
  }

  // Another journal can have opened since the last check, as when a proxy moves the player.
  private void keepRecorded(Map<String, LastPlace> recorded) {
    following.keySet().retainAll(recorded.keySet());
  }

  private static Map<String, Villager> findLoaded(
      ClientLevel level, Map<String, LastPlace> recorded) {
    final Map<String, Villager> loaded = new HashMap<>();
    for (String villagerId : recorded.keySet()) {
      if (find(level, villagerId) instanceof Villager villager) {
        loaded.put(villagerId, villager);
      }
    }
    return loaded;
  }

  private static Entity find(ClientLevel level, String villagerId) {
    return level.getEntity(UUID.fromString(villagerId));
  }

  // Removes the villagers a zombie turned, which vanish where a zombie villager appears.
  private static List<String> takeInfected(ClientLevel level, Map<String, Villager> unloaded) {
    final List<String> infected = new ArrayList<>();
    unloaded.forEach((villagerId, villager) -> {
      if (villager.level() == level
          && !level
              .getEntitiesOfClass(
                  LivingEntity.class,
                  villager.getBoundingBox().inflate(INFECTED_DISTANCE),
                  VillagerFollower::isNewZombieVillager)
              .isEmpty()) {
        infected.add(villagerId);
      }
    });
    unloaded.keySet().removeAll(infected);
    return infected;
  }

  // One that was there before did not come from the villager.
  private static boolean isNewZombieVillager(LivingEntity entity) {
    return entity.tickCount <= JUST_APPEARED_TICKS && isZombieVillager(entity);
  }

  private static boolean isZombieVillager(LivingEntity entity) {
    return BuiltInRegistries.ENTITY_TYPE
        .getKey(entity.getType())
        .toString()
        .equals("minecraft:zombie_villager");
  }

  // For villagers that are no longer loaded. One still near its recorded place needs no line.
  private static List<VillagerSighting> leave(
      Map<String, Villager> villagers, Map<String, LastPlace> recorded) {
    final List<VillagerSighting> sightings = new ArrayList<>();
    villagers.forEach((villagerId, villager) -> {
      if (villager.isDeadOrDying()) {
        sightings.add(gone(villagerId, recorded));
      } else if (hasMoved(villager, recorded.get(villagerId).place())) {
        sightings.add(seen(villagerId, villager, recorded));
      }
    });
    return sightings;
  }

  private static boolean hasMoved(Villager villager, Place recorded) {
    return !dimension(villager).equals(recorded.dimension())
        || !isNear(villager.blockPosition(), recorded);
  }

  private static Set<String> findAbsent(
      ClientLevel level, LocalPlayer player, Map<String, LastPlace> recorded, Set<String> loaded) {
    final Set<String> absent = new HashSet<>();
    recorded.forEach((villagerId, last) -> {
      if (!last.isGone()
          && !loaded.contains(villagerId)
          && last.place().dimension().equals(dimension(player))
          && isNear(player.blockPosition(), last.place())
          && areChunksLoaded(level, last.place())) {
        absent.add(villagerId);
      }
    });
    return absent;
  }

  private static boolean isNear(BlockPos position, Place place) {
    final double distanceSquared = position.distSqr(new BlockPos(place.x(), place.y(), place.z()));
    return distanceSquared < MissingVillagers.NEAR_DISTANCE * MissingVillagers.NEAR_DISTANCE;
  }

  // The place's chunk and the eight around it.
  private static boolean areChunksLoaded(ClientLevel level, Place place) {
    for (int x = -CHUNK_SIZE; x <= CHUNK_SIZE; x += CHUNK_SIZE) {
      for (int z = -CHUNK_SIZE; z <= CHUNK_SIZE; z += CHUNK_SIZE) {
        if (!level.isLoaded(new BlockPos(place.x() + x, place.y(), place.z() + z))) {
          return false;
        }
      }
    }
    return true;
  }

  private static VillagerSeen seen(
      String villagerId, Villager villager, Map<String, LastPlace> recorded) {
    final BlockPos position = villager.blockPosition();
    return new VillagerSeen(
        now(recorded.get(villagerId)),
        villagerId,
        new Place(dimension(villager), position.getX(), position.getY(), position.getZ()));
  }

  private static VillagerGone gone(String villagerId, Map<String, LastPlace> recorded) {
    return new VillagerGone(now(recorded.get(villagerId)), villagerId);
  }

  // Never before the line it replaces, which another computer whose clock is ahead can have
  // written.
  private static Instant now(LastPlace last) {
    final Instant now = Instant.now();
    return now.isBefore(last.time()) ? last.time() : now;
  }

  private static String dimension(Entity entity) {
    return entity.level().dimension().identifier().toString();
  }
}
