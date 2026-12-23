package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.DimensionNames;
import ai.mcbi.answers.GroundDistance;
import ai.mcbi.answers.Position;
import ai.mcbi.answers.ShortList;
import ai.mcbi.journal.Place;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PortalLinksAnswer {
  private PortalLinksAnswer() {}

  // Nearest first. Each line starts from the side the player is on.
  public static List<ChatText> describe(PortalLinks links, Place player) {
    if (links.isEmpty()) {
      return List.of(new ChatText.Translated("mcbi.answers.portals.none"));
    }
    final List<PortalLink> here =
        links.touching(player.dimension()).stream()
            .sorted(Comparator.comparingDouble(link -> distance(link, player)))
            .toList();
    if (here.isEmpty()) {
      return List.of(
          new ChatText.Translated(
              "mcbi.answers.portals.none_here", DimensionNames.name(player.dimension())));
    }
    final List<ChatText> lines = new ArrayList<>();
    for (PortalLink link : ShortList.first(here)) {
      lines.addAll(describe(link, player.dimension()));
    }
    ShortList.more(here)
        .ifPresent(more -> {
          lines.add(more);
          lines.add(new ChatText.Translated("mcbi.answers.portals.see_all"));
        });
    return lines;
  }

  private static double distance(PortalLink link, Place player) {
    final Place portal = near(link, player.dimension());
    return GroundDistance.measureBetween(player.x(), player.z(), portal.x(), portal.z());
  }

  private static Place near(PortalLink link, String dimension) {
    return link.from().dimension().equals(dimension) ? link.from() : link.to();
  }

  private static List<ChatText> describe(PortalLink link, String dimension) {
    if (!link.from().dimension().equals(dimension)) {
      return List.of(line("mcbi.answers.portals.only_arrived", link.to(), link.from()));
    }
    return switch (link.back()) {
      case PortalLink.Return.BothWays both ->
          List.of(
              new ChatText.Translated(
                  "mcbi.answers.portals.both_ways",
                  position(link.from()),
                  position(link.to()),
                  DimensionNames.name(link.to().dimension()),
                  timesUsed(link.timesUsed())));
      case PortalLink.Return.NotKnown notKnown ->
          List.of(line("mcbi.answers.portals.not_known", link.from(), link.to()));
      case PortalLink.Return.Elsewhere elsewhere -> {
        final List<ChatText> lines = new ArrayList<>();
        lines.add(
            new ChatText.Translated(
                "mcbi.answers.portals.elsewhere",
                position(link.from()),
                position(link.to()),
                DimensionNames.name(link.to().dimension()),
                position(elsewhere.arrival())));
        elsewhere.buildAt().map(PortalLinksAnswer::buildAdvice).ifPresent(lines::add);
        yield lines;
      }
    };
  }

  public static ChatText buildAdvice(Place buildAt) {
    return new ChatText.Translated(
        "mcbi.answers.portals.build", DimensionNames.name(buildAt.dimension()), position(buildAt));
  }

  public static ChatText timesUsed(int times) {
    return ChatText.counted(
        times, "mcbi.answers.portals.used_once", "mcbi.answers.portals.used_times");
  }

  private static ChatText line(String key, Place from, Place to) {
    return new ChatText.Translated(
        key, position(from), position(to), DimensionNames.name(to.dimension()));
  }

  private static ChatText position(Place place) {
    return Position.describe(place.x(), place.y(), place.z());
  }
}
