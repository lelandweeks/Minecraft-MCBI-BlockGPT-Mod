package ai.mcbi.gametest;

import java.util.Optional;

// A question as the stub of mcbi.ai received it. authorization is the whole header.
record StubQuestion(String text, Optional<String> authorization) {}
