package ai.mcbi.account;

import ai.mcbi.Mcbi;
import ai.mcbi.answers.ChatComponents;
import ai.mcbi.answers.ChatText;
import ai.mcbi.config.ConfigState;
import ai.mcbi.port.ClientGameCalls;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.util.Util;

// Signs in to and out of an MCBI account, and at startup reads whether the world features need a
// link and checks the saved token.
// Client thread only; the requests run on their own threads.
public final class AccountLink {
  // Chosen: twice the game's usual 5 s, since the message runs to several lines.
  private static final Duration TOAST_TIME = Duration.ofSeconds(10);
  private static final SystemToast.SystemToastId TOAST =
      new SystemToast.SystemToastId(TOAST_TIME.toMillis());

  private final AccountClient client;
  private final AccountState state;
  private final ConfigState config;
  private final SignInPolling polling;
  private final Unlinking unlinking;
  private boolean isSigningIn;

  public AccountLink(AccountClient client, AccountState state, ConfigState config) {
    this.client = client;
    this.state = state;
    this.config = config;
    this.polling = new SignInPolling(client::collectToken, new SystemWaitClock());
    this.unlinking = new Unlinking(client::unlink, new SystemWaitClock());
  }

  public void register() {
    ClientLifecycleEvents.CLIENT_STARTED.register(this::checkAtStartup);
  }

  public Optional<String> handle() {
    return state.credentials().map(Credentials::handle);
  }

  // listener runs after each change to the account or to whether a link is required.
  public void listen(Runnable listener) {
    state.listen(listener);
  }

  public void signIn() {
    if (isSigningIn) {
      sayError(Component.translatable("mcbi.account.signin.waiting"));
      return;
    }
    if (handle().isPresent()) {
      sayError(Component.translatable("mcbi.account.signin.already", handle().get()));
      return;
    }
    isSigningIn = true;
    Thread.ofVirtual().name("mcbi-signin").start(this::runSignIn);
  }

  // The code shows in chat, which the player sees only inside a world.
  public void signInFromSettings() {
    if (Minecraft.getInstance().player == null) {
      toast("mcbi.account.signin.needs_world.title", "mcbi.account.signin.needs_world");
      return;
    }
    signIn();
  }

  public void signOut() {
    final Optional<Credentials> credentials = state.credentials();
    if (credentials.isEmpty()) {
      sayError(Component.translatable("mcbi.account.signout.not_signed_in"));
      return;
    }
    final String token = credentials.get().token();
    Thread.ofVirtual().name("mcbi-signout").start(() -> unlink(token));
    final boolean hasSaved = state.signOut();
    say(Component.translatable("mcbi.account.signed_out"));
    if (!hasSaved) {
      sayError(Component.translatable("mcbi.account.signout.save_failed"));
    }
  }

  // Empty while not linked, or when the development address could let others read the token.
  public Optional<String> token() {
    return state.credentials().filter(linked -> client.canSendSecrets()).map(Credentials::token);
  }

  // Signs out after mcbi.ai answered 401 to a request that carried token. Any thread.
  public void tokenRefused(String token) {
    Minecraft.getInstance().execute(() -> applyCheck(token, new AccountCheck.TokenInvalid()));
  }

  private void checkAtStartup(Minecraft minecraft) {
    final Optional<String> token = state.credentials().map(Credentials::token);
    Thread.ofVirtual().name("mcbi-account-startup").start(() -> runStartupChecks(minecraft, token));
  }

  // Runs on the startup thread. When mcbi.ai cannot answer, its last saved answer stays in use.
  private void runStartupChecks(Minecraft minecraft, Optional<String> token) {
    client
        .fetchLinkRequired()
        .ifPresent(isRequired -> minecraft.execute(() -> state.changeLinkRequired(isRequired)));
    if (token.isEmpty()) {
      return;
    }
    final AccountCheck check = client.checkAccount(token.get());
    minecraft.execute(() -> applyCheck(token.get(), check));
  }

  // The player may have signed out, or in again, while the request ran.
  private void applyCheck(String token, AccountCheck check) {
    if (!state.credentials().map(Credentials::token).equals(Optional.of(token))) {
      return;
    }
    switch (check) {
      case AccountCheck.Valid valid -> keepHandle(token, valid.handle());
      case AccountCheck.TokenInvalid invalid -> {
        state.signOut();
        toast("mcbi.account.token_invalid.title", "mcbi.account.token_invalid");
      }
      case AccountCheck.Unknown unknown -> {}
    }
  }

  // The handle may have changed on mcbi.ai since the sign-in.
  private void keepHandle(String token, String handle) {
    if (!handle().equals(Optional.of(handle))) {
      state.signIn(new Credentials(token, handle));
    }
  }

  // Runs on the sign-in thread. Finishes even when an exception ends the sign-in, so a later
  // sign-in can start.
  private void runSignIn() {
    SignInOutcome outcome;
    try {
      outcome = signInOutcome();
    } catch (RuntimeException exception) {
      Mcbi.LOGGER.warn("The sign-in failed: {}", exception.getClass().getSimpleName());
      outcome = new SignInOutcome.Failed(AccountFailure.UNEXPECTED);
    }
    final SignInOutcome finished = outcome;
    Minecraft.getInstance().execute(() -> finishSignIn(finished));
  }

  // Runs on the sign-in thread.
  private SignInOutcome signInOutcome() {
    return switch (client.startLink(operatingSystem())) {
      case LinkAnswer.Started started -> {
        Minecraft.getInstance().execute(() -> showCode(started.code()));
        yield polling.poll(started.code());
      }
      case LinkAnswer.Failed failed -> new SignInOutcome.Failed(failed.failure());
    };
  }

  // Empty on a system mcbi.ai has no name for.
  private static Optional<String> operatingSystem() {
    return switch (Util.getPlatform()) {
      case OSX -> Optional.of("macos");
      case WINDOWS -> Optional.of("windows");
      case LINUX -> Optional.of("linux");
      case SOLARIS, UNKNOWN -> Optional.empty();
    };
  }

  // Runs on the sign-out thread. The token is kept nowhere else, and goes when the thread ends.
  private void unlink(String token) {
    if (!unlinking.run(token)) {
      Minecraft.getInstance()
          .execute(() -> sayError(Component.translatable("mcbi.account.signout.unlink_failed")));
    }
  }

  // Always in chat, where the link can be clicked.
  private void showCode(LinkCode code) {
    final ChatText lasts =
        ChatText.counted(
            code.expiresIn().toMinutes(), "mcbi.duration.minute", "mcbi.duration.minutes");
    ClientGameCalls.showInChat(
        Component.translatable(
            "mcbi.account.signin.code",
            Component.literal(code.userCode()).withStyle(ChatFormatting.YELLOW),
            ChatComponents.toComponent(lasts)));
    ClientGameCalls.showInChat(approveLink(code.verificationUrlComplete()));
    if (!isChatVisible()) {
      toast("mcbi.account.signin.code_in_chat.title", "mcbi.account.signin.code_in_chat");
    }
  }

  private void finishSignIn(SignInOutcome outcome) {
    isSigningIn = false;
    switch (outcome) {
      case SignInOutcome.SignedIn signedIn -> keepSignIn(signedIn);
      case SignInOutcome.Failed failed ->
          sayError(Component.translatable(failed.failure().langKey()));
    }
  }

  private void keepSignIn(SignInOutcome.SignedIn signedIn) {
    final Credentials credentials = signedIn.credentials();
    // Before the account changes, so an open settings screen shows both together.
    config.change(config.current().withWorldHistoryOn(signedIn.isWorldHistoryOn()));
    final boolean hasSaved = state.signIn(credentials);
    say(Component.translatable("mcbi.account.signed_in", credentials.handle()));
    if (!hasSaved) {
      sayError(Component.translatable("mcbi.account.signin.save_failed"));
    }
  }

  private static Component approveLink(URI uri) {
    return Component.translatable("mcbi.account.signin.link")
        .withStyle(style ->
            style
                .withColor(ChatFormatting.AQUA)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent.OpenUrl(uri))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(uri.toString()))));
  }

  // A toast, not chat, since it may come while no world is open.
  private static void toast(String titleKey, String messageKey) {
    SystemToast.addOrUpdate(
        ClientGameCalls.toasts(),
        TOAST,
        Component.translatable(titleKey),
        Component.translatable(messageKey));
  }

  private static void sayError(Component message) {
    say(message.copy().withStyle(ChatFormatting.RED));
  }

  private static void say(Component message) {
    if (!isChatVisible()) {
      SystemToast.add(
          ClientGameCalls.toasts(),
          TOAST,
          Component.translatable("mcbi.account.toast.title"),
          message);
      return;
    }
    ClientGameCalls.showInChat(message);
  }

  // Chat does not show outside a world, and other screens, such as the settings, cover it.
  private static boolean isChatVisible() {
    final boolean isCovered =
        ClientGameCalls.screen().filter(screen -> !(screen instanceof ChatScreen)).isPresent();
    return Minecraft.getInstance().player != null && !isCovered;
  }
}
