package ai.mcbi.answers;

// Block positions written as the game's /locate writes them.
public final class Position {
  private static final ChatText UNKNOWN_HEIGHT = new ChatText.Plain("~");

  private Position() {}

  public static ChatText describe(int x, int z) {
    return describe(x, UNKNOWN_HEIGHT, z);
  }

  public static ChatText describe(int x, int y, int z) {
    return describe(x, new ChatText.Plain(y), z);
  }

  private static ChatText describe(int x, ChatText y, int z) {
    return new ChatText.Translated(
        "mcbi.answers.position", new ChatText.Plain(x), y, new ChatText.Plain(z));
  }
}
