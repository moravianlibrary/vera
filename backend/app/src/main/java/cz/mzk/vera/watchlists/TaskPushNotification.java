package cz.mzk.vera.watchlists;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// WATCH-push: a single finished run can open its first file directly; the general batch keeps its watchlist link.
final class TaskPushNotification {
    private TaskPushNotification() {}

    static Map<String, Object> fields(List<Run> runs, String watchlistId, boolean english) {
        String watchlistUrl = "/tasks?watchlist=" + watchlistId;
        String body = runs.stream().limit(3).map(Run::name).collect(java.util.stream.Collectors.joining(", "));
        int rest = runs.size() - Math.min(3, runs.size());
        if (rest > 0) body += " +" + rest + (english ? " more" : " další");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("body", body);
        result.put("url", watchlistUrl);
        if (runs.size() == 1 && runs.getFirst().fileId() != null) {
            Run run = runs.getFirst();
            result.put("body", run.name() + (english
                    ? " finished — the file is ready to download; click to open it and download the file"
                    : " dokončen — soubor je připraven ke stažení; klikněte pro otevření a stažení souboru"));
            result.put("url", "/tasks?run=" + run.id());
            result.put("downloadUrl", "/api/tasks/" + run.id() + "/files/" + run.fileId());
            result.put("actions", List.of(Map.of("action", "download", "title", english ? "Download" : "Stáhnout")));
        }
        return result;
    }

    record Run(String id, String name, String fileId) {}
}
