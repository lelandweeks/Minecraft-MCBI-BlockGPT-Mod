package ai.mcbi.measurement;

import java.util.function.Predicate;

// The chunks a table of the report counts.
record Section(String title, Predicate<ChunkSample> holds) {}
