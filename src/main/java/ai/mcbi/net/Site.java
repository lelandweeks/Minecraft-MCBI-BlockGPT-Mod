package ai.mcbi.net;

import ai.mcbi.Mcbi;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

/** Where requests go, and how the mod names itself to the site. */
public record Site(URI address, String userAgent) {
  public static final URI ADDRESS = URI.create("https://mcbi.ai");

  /** The one development setting: points the mod at a local copy of mcbi.ai. */
  public static final String ADDRESS_PROPERTY = "mcbi.address";

  private static final String ORACLE_PATH = "/api/oracle";
  private static final String ASK_PARAMETER = "?ask=";
  private static final String ANSWER_PATH = "/blockgpt/a/";
  private static final Set<String> WEB_SCHEMES = Set.of("http", "https");

  // The characters encodeURIComponent leaves as they are.
  private static final String UNRESERVED =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.!~*'()";
  private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

  /** mcbi.ai, or the address in {@link #ADDRESS_PROPERTY} when it holds a web address. */
  public static Site fromSystemProperty(String userAgent) {
    final String override = System.getProperty(ADDRESS_PROPERTY);
    if (override == null) {
      return new Site(ADDRESS, userAgent);
    }
    final Optional<URI> address = webAddress(override);
    if (address.isEmpty()) {
      Mcbi.LOGGER.warn(
          "Ignoring {}={}: it is not an http or https address", ADDRESS_PROPERTY, override);
      return new Site(ADDRESS, userAgent);
    }
    Mcbi.LOGGER.info(
        "Sending requests to {} instead of {}, as {} asks",
        address.get(),
        ADDRESS,
        ADDRESS_PROPERTY);
    return new Site(address.get(), userAgent);
  }

  public URI oracleUri() {
    return address.resolve(ORACLE_PATH);
  }

  /** BlockGPT with the question typed into its box, built as blockGptAskHref builds it. */
  public URI askUri(String question) {
    return URI.create(address.resolve("/") + ASK_PARAMETER + encodeUriComponent(question));
  }

  // The id is URL-safe, so it goes into the path as it is.
  public URI answerUri(String answerId) {
    return address.resolve(ANSWER_PATH + answerId);
  }

  private static Optional<URI> webAddress(String text) {
    try {
      final URI uri = new URI(text);
      final boolean isWebAddress = WEB_SCHEMES.contains(uri.getScheme()) && uri.getHost() != null;
      return isWebAddress ? Optional.of(uri) : Optional.empty();
    } catch (URISyntaxException exception) {
      return Optional.empty();
    }
  }

  private static String encodeUriComponent(String text) {
    final var encoded = new StringBuilder();
    for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
      final char c = (char) (b & 0xFF);
      if (UNRESERVED.indexOf(c) >= 0) {
        encoded.append(c);
        continue;
      }
      encoded.append('%').append(HEX_DIGITS[(b >> 4) & 0xF]).append(HEX_DIGITS[b & 0xF]);
    }
    return encoded.toString();
  }
}
