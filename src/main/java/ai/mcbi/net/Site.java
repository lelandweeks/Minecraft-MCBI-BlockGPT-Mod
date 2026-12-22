package ai.mcbi.net;

import ai.mcbi.Mcbi;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

public record Site(URI address, String userAgent) {
  public static final URI ADDRESS = URI.create("https://mcbi.ai");

  public static final String ADDRESS_PROPERTY = "mcbi.address";

  private static final String ORACLE_PATH = "/api/oracle";
  private static final String MOD_PATH = "/api/mod/";
  private static final String ASK_PARAMETER = "?ask=";
  private static final String ANSWER_PATH = "/blockgpt/a/";
  private static final Set<String> WEB_SCHEMES = Set.of("http", "https");

  // This computer, as URI.getHost gives it: an IPv6 address keeps its brackets.
  private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

  // The characters encodeURIComponent leaves as they are.
  private static final String UNRESERVED =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.!~*'()";
  private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

  // Every request goes to the Site made here: mcbi.ai, or this computer when the property names it.
  public static Site fromSystemProperty(String userAgent) {
    final String override = System.getProperty(ADDRESS_PROPERTY);
    if (override == null) {
      return new Site(ADDRESS, userAgent);
    }
    final Optional<URI> address =
        webAddress(override).filter(uri -> LOCAL_HOSTS.contains(uri.getHost()));
    if (address.isEmpty()) {
      Mcbi.LOGGER.warn(
          "Ignoring {}={}: it is not an http or https address of this computer, such as"
              + " http://localhost:3000",
          ADDRESS_PROPERTY,
          override);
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

  // endpoint is a path under /api/mod/, such as "settings".
  public URI modUri(String endpoint) {
    return address.resolve(MOD_PATH + endpoint);
  }

  // Over plain http, HttpClient asks to upgrade to HTTP/2, and some local servers then close the
  // connection without an answer.
  public HttpRequest.Builder request(URI uri) {
    final HttpRequest.Builder request = HttpRequest.newBuilder(uri).header("User-Agent", userAgent);
    return isHttps() ? request : request.version(HttpClient.Version.HTTP_1_1);
  }

  private boolean isHttps() {
    return address.getScheme().equals("https");
  }

  // Built as blockGptAskHref builds it on mcbi.ai.
  public URI askUri(String question) {
    return URI.create(address.resolve("/") + ASK_PARAMETER + encodeUriComponent(question));
  }

  // The id is URL-safe, so it goes into the path as it is.
  public URI answerUri(String answerId) {
    return address.resolve(ANSWER_PATH + answerId);
  }

  // Empty unless text is an absolute http or https address.
  public static Optional<URI> webAddress(String text) {
    try {
      final URI uri = new URI(text);
      final boolean isWebAddress = WEB_SCHEMES.contains(uri.getScheme()) && uri.getHost() != null;
      return isWebAddress ? Optional.of(uri) : Optional.empty();
    } catch (URISyntaxException exception) {
      return Optional.empty();
    }
  }

  // For one part of an address, as encodeURIComponent in a browser.
  public static String encodeUriComponent(String text) {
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
