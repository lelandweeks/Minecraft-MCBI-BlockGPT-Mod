package ai.mcbi.access;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FeatureAccessTest {
  @Test
  void featuresAreAllowed() {
    assertTrue(new FeatureAccess().isAllowed());
  }
}
