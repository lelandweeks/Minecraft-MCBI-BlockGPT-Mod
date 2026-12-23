package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.Position;
import ai.mcbi.answers.TimeAgo;
import ai.mcbi.journal.Place;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

// What the Portals tab shows. Without rows, no trip is recorded.
public record PortalPage(ChatText about, List<PortalRow> rows) {
  public PortalPage {
    rows = List.copyOf(rows);
  }

  // names gives the name of the favorite place a portal stands in.
  public static PortalPage describe(
      PortalLinks links, Function<Place, Optional<String>> names, Instant now) {
    final List<PortalLink> ordered =
        links.pairs().stream()
            .sorted(
                Comparator.comparing((PortalLink link) -> !comesBackElsewhere(link))
                    .thenComparing(PortalLink::lastUsed, Comparator.reverseOrder()))
            .toList();
    return new PortalPage(
        about(ordered), ordered.stream().map(link -> row(link, names, now)).toList());
  }

  private static ChatText about(List<PortalLink> links) {
    final List<ChatText> sentences = new ArrayList<>();
    sentences.add(ChatText.counted(links.size(), "mcbi.portals.link", "mcbi.portals.links"));
    final long elsewhere = links.stream().filter(PortalPage::comesBackElsewhere).count();
    if (elsewhere > 0) {
      sentences.add(
          ChatText.counted(elsewhere, "mcbi.portals.elsewhere_one", "mcbi.portals.elsewhere_many"));
    }
    sentences.add(new ChatText.Translated("mcbi.portals.learned"));
    return ChatText.sentences(sentences);
  }

  private static boolean comesBackElsewhere(PortalLink link) {
    return link.back() instanceof PortalLink.Return.Elsewhere;
  }

  private static PortalRow row(
      PortalLink link, Function<Place, Optional<String>> names, Instant now) {
    final boolean isToNether = PortalRules.isNether(link.to());
    final Place overworld = isToNether ? link.from() : link.to();
    final Place nether = isToNether ? link.to() : link.from();
    final List<ChatText> details = new ArrayList<>();
    names
        .apply(overworld)
        .or(() -> names.apply(nether))
        .ifPresent(name ->
            details.add(new ChatText.Translated("mcbi.portals.place", new ChatText.Plain(name))));
    details.add(used(link, now));
    final PortalRow.Way way =
        switch (link.back()) {
          case PortalLink.Return.BothWays both -> PortalRow.Way.BOTH_WAYS;
          case PortalLink.Return.Elsewhere elsewhere -> {
            details.add(arrival(elsewhere.arrival(), names));
            yield isToNether ? PortalRow.Way.ONE_WAY_TO_NETHER : PortalRow.Way.ONE_WAY_TO_OVERWORLD;
          }
          case PortalLink.Return.NotKnown notKnown -> {
            details.add(new ChatText.Translated("mcbi.portals.not_back"));
            yield isToNether
                ? PortalRow.Way.NOT_KNOWN_TO_NETHER
                : PortalRow.Way.NOT_KNOWN_TO_OVERWORLD;
          }
        };
    return new PortalRow(overworld, nether, way, ChatText.sentences(details), advice(link));
  }

  private static ChatText used(PortalLink link, Instant now) {
    final ChatText last = TimeAgo.describe(Duration.between(link.lastUsed(), now));
    return link.timesUsed() == 1
        ? new ChatText.Translated("mcbi.portals.used_once", last)
        : new ChatText.Translated(
            "mcbi.portals.used_times", ChatText.grouped(link.timesUsed()), last);
  }

  private static ChatText arrival(Place arrival, Function<Place, Optional<String>> names) {
    final ChatText position = Position.describe(arrival.x(), arrival.y(), arrival.z());
    return names
        .apply(arrival)
        .map(name ->
            new ChatText.Translated(
                "mcbi.portals.arrive_named", position, new ChatText.Plain(name)))
        .orElseGet(() -> new ChatText.Translated("mcbi.portals.arrive", position));
  }

  private static Optional<ChatText> advice(PortalLink link) {
    return link.back() instanceof PortalLink.Return.Elsewhere elsewhere
        ? elsewhere.buildAt().map(PortalLinksAnswer::buildAdvice)
        : Optional.empty();
  }
}
