package ai.mcbi.pictures;

import ai.mcbi.journal.Place;
import java.nio.file.Path;
import java.time.Instant;

// position is where the player stood in the portal, one end of a recorded trip.
public record SavedPicture(Place position, Instant takenAt, Path file) {}
