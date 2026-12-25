package ai.mcbi.pictures;

// What the line in the corner tells a player near a portal without a picture.
public sealed interface PictureHint {
  record LookAtIt() implements PictureHint {}

  record StepBack() implements PictureHint {}

  record HoldStill(int seconds) implements PictureHint {}

  record Taken() implements PictureHint {}
}
