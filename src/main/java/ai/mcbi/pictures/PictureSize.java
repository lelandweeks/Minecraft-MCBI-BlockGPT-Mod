package ai.mcbi.pictures;

// The size every picture is saved in, and how one of the window becomes that.
public final class PictureSize {
  // The requirement's.
  public static final int WIDTH = 288;
  public static final int HEIGHT = 162;

  private PictureSize() {}

  // How many times smaller the game's screenshot function makes the window. It takes only a number
  // that divides both sides, so 1 when they have none in common.
  public static int shrinkFactor(int windowWidth, int windowHeight) {
    for (int factor = Math.min(windowWidth / WIDTH, windowHeight / HEIGHT); factor > 1; factor--) {
      if (windowWidth % factor == 0 && windowHeight % factor == 0) {
        return factor;
      }
    }
    return 1;
  }

  // The largest part of a picture's middle that has the saved picture's shape.
  public static Crop crop(int width, int height) {
    final int cropWidth = Math.min(width, Math.max(1, height * WIDTH / HEIGHT));
    final int cropHeight = Math.min(height, Math.max(1, width * HEIGHT / WIDTH));
    return new Crop((width - cropWidth) / 2, (height - cropHeight) / 2, cropWidth, cropHeight);
  }

  public record Crop(int left, int top, int width, int height) {}
}
