package ai.mcbi.access;

// Every gated feature asks here before it runs. /mcbi questions and the journal never ask.
public final class FeatureAccess {
  public boolean isAllowed() {
    return true;
  }
}
