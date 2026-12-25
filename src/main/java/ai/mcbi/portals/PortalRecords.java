package ai.mcbi.portals;

import ai.mcbi.Mcbi;
import ai.mcbi.journal.OpenJournal;
import ai.mcbi.journal.PortalStar;
import ai.mcbi.journal.PortalTrip;
import ai.mcbi.pictures.PictureFolder;
import ai.mcbi.pictures.SavedPicture;
import java.io.IOException;
import java.util.List;

// Everything the mod knows about the nether portals of one world.
public record PortalRecords(
    List<PortalTrip> trips, List<SavedPicture> pictures, List<PortalStar> stars) {
  public PortalRecords {
    trips = List.copyOf(trips);
    pictures = List.copyOf(pictures);
    stars = List.copyOf(stars);
  }

  // Journal thread only.
  public static PortalRecords read(OpenJournal open) {
    return new PortalRecords(
        open.journal().portalTrips(),
        pictures(new PictureFolder(open.folder())),
        open.journal().portalStars());
  }

  private static List<SavedPicture> pictures(PictureFolder folder) {
    try {
      return folder.list();
    } catch (IOException exception) {
      Mcbi.LOGGER.warn("Could not list the portal pictures", exception);
      return List.of();
    }
  }
}
