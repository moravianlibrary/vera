package cz.mzk.vera.domain;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Texts {
    private Texts() {}

    public static Map<String, String> toSave(Map<String, String> texts) {
        Map<String, String> saved = new LinkedHashMap<>();
        for (String language : new String[] {"cs", "en"}) {
            String text = texts.get(language);
            if (text != null && !text.trim().isEmpty()) {
                saved.put(language, text.trim());
            }
        }
        return saved;
    }
}
