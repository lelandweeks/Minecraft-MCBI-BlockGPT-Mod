package ai.mcbi.gametest;

import ai.mcbi.structures.DrawnLine;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

// The lines in the structure stack's corner. Client thread only, except for the methods that wait.
public final class DrawnStack {
  // Static because the game makes the stack once at startup, before any test runs.
  private static Supplier<List<DrawnLine>> source = List::of;

  // Chosen: ten of the stack's once-a-second scans, for a slow CI runner.
  private static final int TIMEOUT_TICKS = 10 * 20;

  private DrawnStack() {}

  public static void follow(Supplier<List<DrawnLine>> lines) {
    source = lines;
  }

  // Test thread.
  static void waitFor(ClientGameTestContext context, List<Line> expected) {
    try {
      context.waitFor(client -> lines().equals(expected), TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<Line> drawn = context.computeOnClient(client -> lines());
      throw new AssertionError("The stack draws " + drawn + " and not " + expected, error);
    }
  }

  // Test thread. Whatever else is there. Gives the text of the first line that has the icon and
  // matches.
  static String waitForLine(ClientGameTestContext context, String icon, Pattern expected) {
    try {
      context.waitFor(client -> texts(icon, expected).findFirst().isPresent(), TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<Line> drawn = context.computeOnClient(client -> lines());
      throw new AssertionError("The corner has " + drawn + " and no " + expected, error);
    }
    return context.computeOnClient(client -> texts(icon, expected).findFirst().orElseThrow());
  }

  // Test thread. The lines with the icon, top to bottom, are as many as expected, and each matches.
  static void waitForLines(ClientGameTestContext context, String icon, List<Pattern> expected) {
    try {
      context.waitFor(client -> matches(icon, expected), TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<Line> drawn = context.computeOnClient(client -> lines());
      throw new AssertionError("The corner has " + drawn + " and not " + expected, error);
    }
  }

  private static boolean matches(String icon, List<Pattern> expected) {
    final List<String> names =
        lines().stream().filter(line -> line.icon().equals(icon)).map(Line::name).toList();
    return names.size() == expected.size()
        && IntStream.range(0, names.size())
            .allMatch(i -> expected.get(i).matcher(names.get(i)).matches());
  }

  // Test thread.
  static void waitForNoLine(ClientGameTestContext context, String icon) {
    final Pattern any = Pattern.compile(".*");
    try {
      context.waitFor(client -> texts(icon, any).findFirst().isEmpty(), TIMEOUT_TICKS);
    } catch (AssertionError error) {
      final List<Line> drawn = context.computeOnClient(client -> lines());
      throw new AssertionError("The corner still has " + drawn, error);
    }
  }

  private static Stream<String> texts(String icon, Pattern expected) {
    return lines().stream()
        .filter(line -> line.icon().equals(icon) && expected.matcher(line.name()).matches())
        .map(Line::name);
  }

  // Top to bottom. A wrapped line reads as one.
  static List<Line> lines() {
    return source.get().stream()
        .map(line ->
            new Line(String.join(" ", line.rows()), line.icon().map(DrawnStack::itemId).orElse("")))
        .toList();
  }

  private static String itemId(ItemStack icon) {
    return BuiltInRegistries.ITEM.getKey(icon.getItem()).toString();
  }

  // icon is an item's id, and empty for a line without one.
  record Line(String name, String icon) {}
}
