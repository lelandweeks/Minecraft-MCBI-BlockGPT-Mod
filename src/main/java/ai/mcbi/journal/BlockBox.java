package ai.mcbi.journal;

// Block coordinates, both corners inclusive.
public record BlockBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}
