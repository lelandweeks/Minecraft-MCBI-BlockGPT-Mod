package ai.mcbi.access;

// Every gated feature asks here before it runs. /mcbi questions, the journal and the settings
// screen never ask.
public final class FeatureAccess {
  public boolean isAllowed() {
    return true;
  }
}
