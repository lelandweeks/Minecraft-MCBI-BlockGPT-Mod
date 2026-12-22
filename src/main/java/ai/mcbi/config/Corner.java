package ai.mcbi.config;

import java.util.Arrays;
import java.util.Optional;

public enum Corner {
  LOWER_LEFT("lower_left"),
  LOWER_RIGHT("lower_right"),
  UPPER_LEFT("upper_left"),
  UPPER_RIGHT("upper_right");

  private final String configName;

  Corner(String configName) {
    this.configName = configName;
  }

  public static Optional<Corner> fromConfigName(String name) {
    return Arrays.stream(values()).filter(corner -> corner.configName.equals(name)).findFirst();
  }

  public String configName() {
    return configName;
  }

  // The settings screen cycles in declaration order, so this order is what players see.
  public Corner next() {
    return values()[(ordinal() + 1) % values().length];
  }

  public boolean isLower() {
    return this == LOWER_LEFT || this == LOWER_RIGHT;
  }

  public boolean isLeft() {
    return this == LOWER_LEFT || this == UPPER_LEFT;
  }
}
