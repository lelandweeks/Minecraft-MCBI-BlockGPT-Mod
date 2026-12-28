package ai.mcbi.portals;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.TimeAgo;
import ai.mcbi.journal.Place;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

// What the Portals tab shows. Without rows, no portal is known.
public record PortalPage(ChatText about, List<PortalRow> rows) {
  // Starred first, then the most used, then the latest used.
  private static final Comparator<PortalLink> MOST_USED =
      Comparator.comparingInt(PortalLink::timesUsed).thenComparing(PortalLink::lastUsed).reversed();

  public PortalPage {
    rows = List.copyOf(rows);
  }

  public static PortalPage describe(PortalLinks links, PortalNames names, Instant now) {
    final List<PortalLink> pairs = links.pairs().stream().sorted(MOST_USED).toList();
    final List<PortalRow> rows = new ArrayList<>();
    for (PortalLink link : pairs) {
      rows.add(row(link, links, names, now));
    }
    for (Place portal : links.unused()) {
      rows.add(unusedRow(portal, links.stars(portal), names));
    }
    // Keeps the order above among the starred rows and among the others.
    rows.sort(Comparator.comparing(row -> !row.star().isOn()));
    return new PortalPage(about(pairs), rows);
  }

  private static ChatText about(List<PortalLink> links) {
    final List<ChatText> sentences = new ArrayList<>();
    if (!links.isEmpty()) {
      sentences.add(ChatText.counted(links.size(), "mcbi.portals.link", "mcbi.portals.links"));
    }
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

  private static PortalRow row(PortalLink link, PortalLinks links, PortalNames names, Instant now) {
    final boolean isToNether = PortalRules.isNether(link.to());
    final Place overworld = isToNether ? link.from() : link.to();
    final Place nether = isToNether ? link.to() : link.from();
    final Optional<String> name = names.at(overworld).or(() -> names.at(nether));
    final List<ChatText> details = new ArrayList<>();
    name.map(PortalPage::sentence).ifPresent(details::add);
    details.add(used(link, now));
    Optional<PortalRow.WayBack> wayBack = Optional.empty();
    Optional<ChatText> advice = Optional.empty();
    final PortalRow.Way way =
        switch (link.back()) {
          case PortalLink.Return.BothWays both -> PortalRow.Way.BOTH_WAYS;
          case PortalLink.Return.Elsewhere elsewhere -> {
            wayBack = Optional.of(wayBack(elsewhere.arrival(), names));
            advice = elsewhere.advice().map(build -> build.describe(names));
            yield isToNether ? PortalRow.Way.ONE_WAY_TO_NETHER : PortalRow.Way.ONE_WAY_TO_OVERWORLD;
          }
          case PortalLink.Return.NotKnown notKnown -> {
            details.add(new ChatText.Translated("mcbi.portals.not_back"));
            yield isToNether
                ? PortalRow.Way.NOT_CONNECTED_TO_NETHER
                : PortalRow.Way.NOT_CONNECTED_TO_OVERWORLD;
          }
        };
    return new PortalRow(
        side(overworld, link, links, names),
        side(nether, link, links, names),
        way,
        wayBack,
        new PortalRow.Star(link.from(), links.stars(link)),
        name,
        Optional.of(ChatText.sentences(details)),
        advice);
  }

  private static PortalRow unusedRow(Place portal, List<Place> stars, PortalNames names) {
    final var known = new PortalRow.Side(Optional.of(portal), Optional.empty());
    final var empty = new PortalRow.Side(Optional.empty(), Optional.empty());
    final boolean isNether = PortalRules.isNether(portal);
    final Optional<String> name = names.at(portal);
    return new PortalRow(
        isNether ? empty : known,
        isNether ? known : empty,
        PortalRow.Way.NOT_CONNECTED,
        Optional.empty(),
        new PortalRow.Star(portal, stars),
        name,
        name.map(PortalPage::sentence),
        Optional.empty());
  }

  // The other rows are known by the portal on their other side.
  private static PortalRow.Side side(
      Place portal, PortalLink link, PortalLinks links, PortalNames names) {
    final List<ChatText> sharing =
        links.pairs().stream()
            .filter(other -> !other.from().equals(link.from()))
            .flatMap(other -> other.across(portal).stream())
            .distinct()
            .map(names::describe)
            .toList();
    return new PortalRow.Side(
        Optional.of(portal),
        sharing.isEmpty()
            ? Optional.empty()
            : Optional.of(
                new ChatText.Translated("mcbi.portals.shared", ChatText.joined(sharing))));
  }

  private static ChatText used(PortalLink link, Instant now) {
    final ChatText last = TimeAgo.describe(Duration.between(link.lastUsed(), now));
    return link.timesUsed() == 1
        ? new ChatText.Translated("mcbi.portals.used_once", last)
        : new ChatText.Translated(
            "mcbi.portals.used_times", ChatText.grouped(link.timesUsed()), last);
  }

  private static PortalRow.WayBack wayBack(Place arrival, PortalNames names) {
    final List<ChatText> sentences = new ArrayList<>();
    names.at(arrival).map(PortalPage::sentence).ifPresent(sentences::add);
    sentences.add(new ChatText.Translated("mcbi.portals.arrive"));
    return new PortalRow.WayBack(arrival, ChatText.sentences(sentences));
  }

  private static ChatText sentence(String name) {
    return new ChatText.Translated("mcbi.portals.place", new ChatText.Plain(name));
  }
}
