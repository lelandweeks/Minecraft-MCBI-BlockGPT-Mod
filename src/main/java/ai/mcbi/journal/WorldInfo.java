package ai.mcbi.journal;

import java.util.Optional;

// id is the random id kept in a single-player save, a server's address or a Realm's id. seed is
// known only in single-player.
public record WorldInfo(
    String id, WorldKind kind, String name, String gameVersion, Optional<Long> seed) {}
