package ai.mcbi.structures;

import net.minecraft.world.level.levelgen.structure.StructureStart;

// id is the full id, such as minecraft:village_plains.
public record ReachingStructure(String id, StructureStart start) {}
