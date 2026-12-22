package ai.mcbi.answers;

import ai.mcbi.journal.BlockBox;
import ai.mcbi.journal.LocateSource;
import ai.mcbi.structures.StructureKind;
import java.util.Optional;

// A structure as the answers show it. x and z are the position /locate shows. A structure the
// journal has seen has a box; one the game located has a source instead.
public record ListedStructure(
    StructureKind kind,
    String dimension,
    int x,
    int z,
    Optional<BlockBox> box,
    Optional<LocateSource> source) {}
