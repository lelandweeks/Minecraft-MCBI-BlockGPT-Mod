package ai.mcbi.ask;

// The stream's events are defined in packages/oracle-core/src/protocol.ts on mcbi.ai, except
// world_action, which mcbi.ai does not send yet.
public sealed interface AnswerEvent {
  record AnswerId(String id) implements AnswerEvent {}

  record Text(String text) implements AnswerEvent {}

  // The text is whole; an event for its pictures may still come.
  record TextEnd() implements AnswerEvent {}

  record End() implements AnswerEvent {}

  // mcbi.ai draws pictures or tables with the answer, which chat cannot show.
  record Pictures() implements AnswerEvent {}

  record Error(String code) implements AnswerEvent {}

  record Action(WorldAction action) implements AnswerEvent {}

  record Other() implements AnswerEvent {}
}
