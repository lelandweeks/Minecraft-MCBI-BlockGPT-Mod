package ai.mcbi.answers;

import java.util.List;

// Chat text built without Minecraft classes, turned into the game's components on the client.
public sealed interface ChatText {
  // oneKey takes no argument; manyKey takes the count.
  static ChatText counted(long count, String oneKey, String manyKey) {
    return count == 1 ? new Translated(oneKey) : new Translated(manyKey, new Plain(count));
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

  // Joined with the lang file's list separator.
  record Joined(List<ChatText> items) implements ChatText {
    public Joined {
      items = List.copyOf(items);
    }
  }
}
