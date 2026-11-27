package cz.mzk.vera.plugin.export;

// PLG-api-kinds: Export profile.
public record ExportAnswer(String name, String type, byte[] content) { }
