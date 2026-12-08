package cz.mzk.vera.account;

public final class NotificationLabels {
    private NotificationLabels() {}

    public static String manage(String language) {
        return "en".equals(language) ? "Manage notifications" : "Spravovat oznámení";
    }
}
