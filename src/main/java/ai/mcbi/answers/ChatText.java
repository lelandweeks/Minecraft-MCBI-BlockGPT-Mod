package ai.mcbi.answers;

import java.util.List;
import java.util.Locale;

// Chat text built without Minecraft classes, turned into the game's components on the client.
public sealed interface ChatText {
  // oneKey takes no argument; manyKey takes the count.
  static ChatText counted(long count, String oneKey, String manyKey) {
    return count == 1 ? new Translated(oneKey) : new Translated(manyKey, new Plain(count));
  }

  // 1,024 for 1024.
  static ChatText grouped(long number) {
    return new Plain(String.format(Locale.ROOT, "%,d", number));
  }

  // key is in assets/mcbi/lang/en_us.json.
  record Translated(String key, List<ChatText> args) implements ChatText {
    public Translated {
      args = List.copyOf(args);
    }

    public Translated(String key, ChatText... args) {
      this(key, List.of(args));
    }
  }

  record Plain(String text) implements ChatText {
    public Plain(long number) {
      this(Long.toString(number));
    }
  }

  // key is in the game's own lang files, such as entity.minecraft.zombie.
  record GameName(String key, String fallback) implements ChatText {}

  // Shown in gray, below the lines it is about.
  record Note(ChatText text) implements ChatText {}

  // One after the other. items is not empty.
  static ChatText sentences(List<ChatText> items) {
    return items.stream()
        .reduce((first, second) -> new Translated("mcbi.answers.sentences", first, second))
        .orElseThrow();
  }

  // "A", "A and B", "A, B and C". items is not empty.
  static ChatText joined(List<ChatText> items) {
    ChatText joined = items.getLast();
    if (items.size() > 1) {
      joined = new Translated("mcbi.answers.list_last", items.get(items.size() - 2), joined);
    }
    for (int i = items.size() - 3; i >= 0; i--) {
      joined = new Translated("mcbi.answers.list_more", items.get(i), joined);
    }
    return joined;
  }
}
