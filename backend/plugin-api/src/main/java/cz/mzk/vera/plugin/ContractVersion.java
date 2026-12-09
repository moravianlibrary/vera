package cz.mzk.vera.plugin;

// PLG-contract; PLG-api-version.
public final class ContractVersion {
    public static final String CURRENT = "1.0";

    private ContractVersion() {}

    public static boolean accepts(String declared) {
        if (declared == null || !declared.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?")) {
            return false;
        }
        String[] parts = declared.split("\\.");
        String[] currentParts = CURRENT.split("\\.");
        try {
            return Integer.parseInt(parts[0]) == Integer.parseInt(currentParts[0])
                    && Integer.parseInt(parts[1]) <= Integer.parseInt(currentParts[1]);
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}
