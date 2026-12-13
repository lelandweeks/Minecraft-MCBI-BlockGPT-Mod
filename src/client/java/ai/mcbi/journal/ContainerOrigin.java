package ai.mcbi.journal;

import java.util.List;

// Where the contents of an opened container screen came from.
sealed interface ContainerOrigin {
  record EnderChest() implements ContainerOrigin {}

  record Placed(List<Place> places, String blockId) implements ContainerOrigin {}

  record Unplaced() implements ContainerOrigin {}
}
