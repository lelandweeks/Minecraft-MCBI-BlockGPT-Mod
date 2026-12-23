package ai.mcbi.answers;

import ai.mcbi.journal.PlayedSession;
import ai.mcbi.structures.StructureNames;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SessionAnswer {
  private SessionAnswer() {}

  // session ends now, as PlayedSession.until makes it.
  public static List<ChatText> describeCurrent(PlayedSession session, StructureNames names) {
    return describe(
        new ChatText.Translated(
            "mcbi.answers.session.current", ShortDuration.describe(session.played())),
        session,
        names);
  }

  public static List<ChatText> describeLast(
      Optional<PlayedSession> last, StructureNames names, Instant now) {
    if (last.isEmpty()) {
      return List.of(new ChatText.Translated("mcbi.answers.session.first"));
    }
    final PlayedSession session = last.get();
    return describe(
        new ChatText.Translated(
            "mcbi.answers.session.last",
            ShortDuration.describe(session.played()),
            TimeAgo.describe(Duration.between(session.end(), now))),
        session,
        names);
  }

  private static List<ChatText> describe(
      ChatText time, PlayedSession session, StructureNames names) {
    final List<ChatText> found = new ArrayList<>();
    if (session.newChunks() > 0) {
      found.add(
          ChatText.counted(
              session.newChunks(), "mcbi.answers.session.chunk", "mcbi.answers.session.chunks"));
    }
    addStructures(found, session, names);
    final List<ChatText> happened = new ArrayList<>();
    if (session.deaths() > 0) {
      happened.add(
          ChatText.counted(
              session.deaths(), "mcbi.answers.session.death", "mcbi.answers.session.deaths"));
    }
    if (session.portalTrips() > 0) {
      happened.add(
          ChatText.counted(
              session.portalTrips(),
              "mcbi.answers.session.portal_trip",
              "mcbi.answers.session.portal_trips"));
    }
    final List<ChatText> lines = new ArrayList<>(List.of(time));
    if (found.isEmpty() && happened.isEmpty()) {
      lines.add(new ChatText.Translated("mcbi.answers.session.nothing_new"));
    }
    addSentences(lines, found);
    addSentences(lines, happened);
    return lines;
  }

  // "Found 2 structures: Mineshaft, Village.", with each kind named once.
  private static void addStructures(
      List<ChatText> sentences, PlayedSession session, StructureNames names) {
    final List<ListedStructure> found =
        ListedStructures.combine(session.structures(), session.locatedStructures(), names);
    if (found.isEmpty()) {
      return;
    }
    final List<String> kinds =
        found.stream().map(structure -> structure.kind().name()).distinct().sorted().toList();
    final ChatText list = new ChatText.Plain(String.join(", ", ShortList.first(kinds)));
    sentences.add(
        found.size() == 1
            ? new ChatText.Translated("mcbi.answers.session.structure", list)
            : new ChatText.Translated(
                "mcbi.answers.session.structures", new ChatText.Plain(found.size()), list));
    ShortList.more(kinds).ifPresent(sentences::add);
  }

  private static void addSentences(List<ChatText> lines, List<ChatText> sentences) {
    sentences.stream()
        .reduce((first, second) -> new ChatText.Translated("mcbi.answers.sentences", first, second))
        .ifPresent(lines::add);
  }
}
