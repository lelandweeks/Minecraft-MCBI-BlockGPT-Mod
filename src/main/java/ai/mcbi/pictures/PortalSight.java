package ai.mcbi.pictures;

// How the player sees a portal within the distance a picture can be taken from.
public enum PortalSight {
  TOO_CLOSE,
  NOT_LOOKED_AT,
  // In the middle of the view, with nothing in front of it.
  LOOKED_AT
}
