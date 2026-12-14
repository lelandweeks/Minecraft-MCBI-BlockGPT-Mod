package ai.mcbi.answers;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ChatComponents {
  private ChatComponents() {}

  public static MutableComponent toComponent(ChatText text) {
    return switch (text) {
      case ChatText.Translated translated ->
          Component.translatable(translated.key(), args(translated.args()));
      case ChatText.Plain plain -> Component.literal(plain.text());
      case ChatText.GameName name ->
          Component.translatableWithFallback(name.key(), name.fallback());
      case ChatText.Joined joined -> joined(joined.items());
    };
  }

  private static Object[] args(List<ChatText> args) {
    return args.stream().map(ChatComponents::toComponent).toArray();
  }

  private static MutableComponent joined(List<ChatText> items) {
    final MutableComponent list = Component.empty();
    for (int i = 0; i < items.size(); i++) {
      if (i > 0) {
        list.append(Component.translatable("mcbi.answers.list_separator"));
      }
      list.append(toComponent(items.get(i)));
    }
    return list;
  }
}
