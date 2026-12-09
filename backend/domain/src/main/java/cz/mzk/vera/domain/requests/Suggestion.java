package cz.mzk.vera.domain.requests;

// [ENT-request] §4.13: classifier suggestion shown on a request row.
public record Suggestion(String categoryId, String reason, Classifier classifier) {}
