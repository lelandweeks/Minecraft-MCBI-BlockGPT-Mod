package ai.mcbi.ask;

// The stream's events are defined in packages/oracle-core/src/protocol.ts on mcbi.ai.
public sealed interface AnswerEvent {
  record AnswerId(String id) implements AnswerEvent {}

  record Text(String text) implements AnswerEvent {}

  record End() implements AnswerEvent {}

  record Error(String code) implements AnswerEvent {}

  record Other() implements AnswerEvent {}
}
