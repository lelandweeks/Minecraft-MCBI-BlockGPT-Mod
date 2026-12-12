package ai.mcbi.config;

import java.util.Arrays;
import java.util.Optional;

/** A corner of the screen, spelled in the config file as {@code lower_left} and so on. */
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
    return Arrays.stream(values()).filter(c -> c.configName.equals(name)).findFirst();
  }

  public String configName() {
    return configName;
  }

  public boolean isLower() {
    return this == LOWER_LEFT || this == LOWER_RIGHT;
  }

  public boolean isLeft() {
    return this == LOWER_LEFT || this == UPPER_LEFT;
  }
}
