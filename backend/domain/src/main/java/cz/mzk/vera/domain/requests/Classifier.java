package cz.mzk.vera.domain.requests;

// [ENT-request] §4.13: the classifier identity accompanying its suggestion.
public record Classifier(String id, String name) {}
