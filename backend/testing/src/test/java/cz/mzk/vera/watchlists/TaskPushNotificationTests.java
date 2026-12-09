package cz.mzk.vera.watchlists;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskPushNotificationTests {
    @Test
    void oneRunWithAFileNamesTheReadyFileAndOffersDownload() {
        Map<String, Object> fields = TaskPushNotification.fields(
                List.of(new TaskPushNotification.Run("run-1", "MZK Export", "file-1")), "watchlist-1", true);

        assertThat(fields).containsEntry("body",
                "MZK Export finished — the file is ready to download; click to open it and download the file")
                .containsEntry("url", "/tasks?run=run-1")
                .containsEntry("downloadUrl", "/api/tasks/run-1/files/file-1")
                .containsEntry("actions", List.of(Map.of("action", "download", "title", "Download")));
    }

    @Test
    void oneRunWithoutFilesKeepsTheWatchlistLinkAndHasNoAction() {
        Map<String, Object> fields = TaskPushNotification.fields(
                List.of(new TaskPushNotification.Run("run-1", "MZK Export", null)), "watchlist-1", false);

        assertThat(fields).containsEntry("body", "MZK Export").containsEntry("url", "/tasks?watchlist=watchlist-1")
                .doesNotContainKeys("downloadUrl", "actions");
    }

    @Test
    void severalRunsKeepTheWatchlistLinkAndSummarizeTheRest() {
        Map<String, Object> fields = TaskPushNotification.fields(List.of(
                new TaskPushNotification.Run("run-1", "Export one", "file-1"),
                new TaskPushNotification.Run("run-2", "Export two", null)), "watchlist-1", true);

        assertThat(fields).containsEntry("body", "Export one, Export two")
                .containsEntry("url", "/tasks?watchlist=watchlist-1")
                .doesNotContainKeys("downloadUrl", "actions");
    }
}
