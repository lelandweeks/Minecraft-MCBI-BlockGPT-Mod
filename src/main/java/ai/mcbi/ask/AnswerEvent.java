package ai.mcbi.ask;

/**
 * One line of the answer stream, as far as the mod reads it. The stream's events are listed in
 * packages/oracle-core/src/protocol.ts.
 */
public sealed interface AnswerEvent {
  // Names the answer mcbi.ai saved; sent as the stream's first line.
  record AnswerId(String id) implements AnswerEvent {}

  /** One piece of the answer's text. */
  record Text(String text) implements AnswerEvent {}

  /** {@code answered} or {@code done}: the answer's text is whole. */
  record End() implements AnswerEvent {}

  /** The service failed the question; {@code code} is its error, or empty. */
  record Error(String code) implements AnswerEvent {}

  /** An event the mod has no use for, such as {@code sources} or {@code spent}. */
  record Other() implements AnswerEvent {}
}
