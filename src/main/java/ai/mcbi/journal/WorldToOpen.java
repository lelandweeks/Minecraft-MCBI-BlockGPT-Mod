package ai.mcbi.journal;

import java.nio.file.Path;

public record WorldToOpen(
    Path journalFolder, WorldSource source, String name, String gameVersion) {}
