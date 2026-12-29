package ai.mcbi.measurement;

// id is the full id. x and z are the chunk the structure starts in.
record PlacedStructure(String id, int x, int z) {
  String toText() {
    return id + "@" + x + "," + z;
  }

  static PlacedStructure fromText(String text) {
    final String[] parts = text.split("[@,]");
    return new PlacedStructure(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
  }
}
