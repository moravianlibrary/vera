package cz.mzk.vera.domain.requests;

// Classifier suggestion shown on a request row.
public record Suggestion(String categoryId, String reason, Classifier classifier) {}
