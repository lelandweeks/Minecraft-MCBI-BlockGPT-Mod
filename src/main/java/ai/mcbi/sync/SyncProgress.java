package ai.mcbi.sync;

// confirmedEvent is how many events the site holds from this computer. sentEvent is how many it may
// hold, counting a request whose answer never came. confirmedBytes is where in events.jsonl the
// first line the site does not hold starts.
public record SyncProgress(int confirmedEvent, int sentEvent, long confirmedBytes) {
  public static final SyncProgress NONE = new SyncProgress(0, 0, 0);

  public SyncProgress withSent(int count) {
    return new SyncProgress(
        confirmedEvent, Math.max(sentEvent, confirmedEvent + count), confirmedBytes);
  }

  // Whether the sends from here explain the site's count of the events it holds.
  public boolean explains(int siteCount) {
    return siteCount >= confirmedEvent && siteCount <= sentEvent;
  }

  // For a count this explains. pending is what follows confirmedBytes.
  public SyncProgress confirm(int siteCount, PendingLines pending) {
    return new SyncProgress(siteCount, siteCount, pending.endAfter(siteCount - confirmedEvent));
  }
}
