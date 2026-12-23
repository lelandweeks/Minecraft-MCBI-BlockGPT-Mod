package ai.mcbi.portals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.answers.ChatText;
import ai.mcbi.answers.GroundDistance;
import ai.mcbi.answers.SampleWorld;
import ai.mcbi.journal.Place;
import ai.mcbi.journal.PortalTrip;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PortalLinksTest {
  private static final Instant TIME = Instant.parse("2026-12-13T10:15:30Z");
  private static final Place OVERWORLD_PORTAL = new Place("minecraft:overworld", 104, 64, -212);
  private static final Place NETHER_PORTAL = new Place("minecraft:the_nether", 13, 70, -27);

  // The links of the sample world hold the facts expected.json gives for them, nearest first.
  @Test
  void theLinksOfTheSampleWorld() {
    for (SampleWorld.Case sample : SampleWorld.cases("list_portals")) {
      final PortalLinks links = PortalLinks.from(sample.journal().portalTrips());
      final JsonObject facts = sample.facts();
      if (facts.has("no_trips")) {
        assertTrue(links.isEmpty(), sample.name());
        continue;
      }
      final List<PortalLink> here =
          links.touching(sample.player().dimension()).stream()
              .sorted(Comparator.comparingDouble(link -> distance(link, sample.player())))
              .toList();
      final int listed = facts.getAsJsonArray("portals").size();
      assertEquals(listed + facts.get("more").getAsInt(), here.size(), sample.name());
      for (int i = 0; i < listed; i++) {
        final JsonObject portal = facts.getAsJsonArray("portals").get(i).getAsJsonObject();
        assertEquals(link(portal), here.get(i), sample.name());
      }
    }
  }

  @Test
  void aLinkWithoutATripBackSaysSo() {
    final PortalLinks links =
        PortalLinks.from(List.of(new PortalTrip(TIME, OVERWORLD_PORTAL, NETHER_PORTAL)));

    assertEquals(
        List.of(
            text(
                "not_known",
                position(OVERWORLD_PORTAL),
                position(NETHER_PORTAL),
                new ChatText.Translated("mcbi.dimension.the_nether"))),
        PortalLinksAnswer.describe(links, OVERWORLD_PORTAL));
    assertEquals(
        List.of(
            text(
                "only_arrived",
                position(NETHER_PORTAL),
                position(OVERWORLD_PORTAL),
                new ChatText.Translated("mcbi.dimension.overworld"))),
        PortalLinksAnswer.describe(links, NETHER_PORTAL));
  }

  @Test
  void anAnswerThatLeavesPortalsOutNamesTheTab() {
    final List<PortalTrip> trips =
        IntStream.range(0, 6)
            .mapToObj(i ->
                new PortalTrip(
                    TIME, new Place("minecraft:overworld", 1000 * i, 64, 0), NETHER_PORTAL))
            .toList();

    final List<ChatText> lines =
        PortalLinksAnswer.describe(PortalLinks.from(trips), OVERWORLD_PORTAL);

    assertEquals(
        List.of(
            new ChatText.Translated("mcbi.answers.more", new ChatText.Plain(1)), text("see_all")),
        lines.subList(lines.size() - 2, lines.size()));
  }

  @Test
  void noAdviceToBuildWhereAPortalAlreadyStands() {
    final var older = new Place("minecraft:overworld", 100, 64, -230);
    final var newer = new Place("minecraft:overworld", 106, 70, -212);
    final PortalLinks links =
        PortalLinks.from(
            List.of(
                new PortalTrip(TIME, NETHER_PORTAL, older),
                new PortalTrip(TIME.plusSeconds(60), newer, NETHER_PORTAL)));

    assertEquals(
        List.of(new PortalLink.Return.Elsewhere(older, Optional.empty())),
        links.touching("minecraft:overworld").stream()
            .filter(link -> link.from().equals(newer))
            .map(PortalLink::back)
            .toList());
  }

  @Test
  void aPortalThatWasOnlyArrivedAtGoesOnceItsSourceLeadsElsewhere() {
    final var rebuilt = new Place("minecraft:overworld", 120, 64, -212);
    final PortalLinks links =
        PortalLinks.from(
            List.of(
                new PortalTrip(TIME, NETHER_PORTAL, OVERWORLD_PORTAL),
                new PortalTrip(TIME.plusSeconds(60), rebuilt, NETHER_PORTAL),
                new PortalTrip(TIME.plusSeconds(120), NETHER_PORTAL, rebuilt)));

    assertEquals(
        List.of(rebuilt),
        links.touching("minecraft:overworld").stream().map(PortalLink::from).toList());
  }

  @Test
  void tripsOutsideTheOverworldAndTheNetherAreLeftOut() {
    final var mine = new Place("example:mining", 1, 64, 2);

    assertTrue(PortalLinks.from(List.of(new PortalTrip(TIME, mine, NETHER_PORTAL))).isEmpty());
    assertTrue(
        PortalLinks.from(List.of(new PortalTrip(TIME, OVERWORLD_PORTAL, OVERWORLD_PORTAL)))
            .isEmpty());
    assertEquals(
        List.of(text("none")),
        PortalLinksAnswer.describe(PortalLinks.from(List.of()), OVERWORLD_PORTAL));
  }

  private static PortalLink link(JsonObject portal) {
    final Place here = SampleWorld.place(portal.getAsJsonObject("portal"));
    final Place other = SampleWorld.place(portal.getAsJsonObject("other_side"));
    final boolean isFromHere = portal.get("travelled").getAsString().equals("from_here");
    return new PortalLink(
        isFromHere ? here : other,
        isFromHere ? other : here,
        switch (portal.get("link").getAsString()) {
          case "both_ways" -> new PortalLink.Return.BothWays();
          case "comes_back_elsewhere" ->
              new PortalLink.Return.Elsewhere(
                  SampleWorld.place(portal.getAsJsonObject("comes_back_at")),
                  Optional.ofNullable(portal.get("build_at"))
                      .map(JsonElement::getAsJsonObject)
                      .map(SampleWorld::place));
          default -> new PortalLink.Return.NotKnown();
        },
        portal.get("times_used").getAsInt(),
        Instant.parse(portal.get("last_used").getAsString()));
  }

  private static double distance(PortalLink link, Place player) {
    final boolean isFrom = link.from().dimension().equals(player.dimension());
    final Place portal = isFrom ? link.from() : link.to();
    return GroundDistance.measureBetween(player.x(), player.z(), portal.x(), portal.z());
  }

  private static ChatText position(Place place) {
    return new ChatText.Translated(
        "mcbi.answers.position",
        new ChatText.Plain(place.x()),
        new ChatText.Plain(place.y()),
        new ChatText.Plain(place.z()));
  }

  private static ChatText text(String key, ChatText... args) {
    return new ChatText.Translated("mcbi.answers.portals." + key, List.of(args));
  }
}
