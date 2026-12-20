package ai.mcbi.net;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

// A UTF-8 text body that fails with an IOException once it passes maxBytes, as Java 25's
// BodyHandlers.limiting does. The mod also runs on Java 21, which does not have it.
public final class LimitedBody implements HttpResponse.BodySubscriber<String> {
  private final HttpResponse.BodySubscriber<String> text =
      HttpResponse.BodySubscribers.ofString(StandardCharsets.UTF_8);
  private final long maxBytes;
  private long receivedBytes;
  private boolean isTooLong;
  private Flow.Subscription subscription;

  private LimitedBody(long maxBytes) {
    this.maxBytes = maxBytes;
  }

  public static HttpResponse.BodyHandler<String> text(long maxBytes) {
    return response -> new LimitedBody(maxBytes);
  }

  @Override
  public CompletionStage<String> getBody() {
    return text.getBody();
  }

  @Override
  public void onSubscribe(Flow.Subscription subscription) {
    this.subscription = subscription;
    text.onSubscribe(subscription);
  }

  @Override
  public void onNext(List<ByteBuffer> buffers) {
    if (isTooLong) {
      return;
    }
    for (ByteBuffer buffer : buffers) {
      receivedBytes += buffer.remaining();
    }
    if (receivedBytes > maxBytes) {
      isTooLong = true;
      subscription.cancel();
      text.onError(new IOException("The body is longer than " + maxBytes + " bytes"));
      return;
    }
    text.onNext(buffers);
  }

  @Override
  public void onError(Throwable error) {
    if (!isTooLong) {
      text.onError(error);
    }
  }

  @Override
  public void onComplete() {
    if (!isTooLong) {
      text.onComplete();
    }
  }
}
