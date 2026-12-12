package ai.mcbi.structures;

import java.util.Optional;

/** One line of the structure stack: a name, and the id of the item drawn as its icon. */
public record StructureLine(String name, Optional<String> itemId) {}
