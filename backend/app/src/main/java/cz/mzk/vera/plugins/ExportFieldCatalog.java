package cz.mzk.vera.plugins;

import java.util.List;

public final class ExportFieldCatalog {
    private ExportFieldCatalog() {}

    public static List<Field> builtIns() {
        return List.of(
                new Field("document.title", "Document title", "Název dokumentu", "public"),
                new Field("document.catalogId", "Catalog ID", "ID katalogu", "public"),
                new Field("document.unit", "Volume", "Svazek", "staff"),
                new Field("document.barcode", "Barcode", "Čárový kód", "staff"),
                new Field("iteration.shelfMark", "Shelf mark", "Signatura", "staff"),
                new Field("iteration.pages", "Pages", "Počet stran", "staff"),
                new Field("iteration.category", "Category", "Kategorie", "staff"),
                new Field("iteration.priority", "Priority", "Priorita", "staff"),
                new Field("iteration.project", "Project", "Projekt", "staff"),
                new Field("iteration.status", "Status", "Stav", "staff"),
                new Field("list.number", "List number", "Číslo seznamu", "staff"),
                new Field("request.number", "Request number", "Číslo žádosti", "public"),
                new Field("request.askerCount", "People asking", "Počet žadatelů", "staff"));
    }

    public static boolean hasBuiltIn(String name) {
        return builtIns().stream().anyMatch(field -> field.name().equals(name));
    }

    public record Field(String name, String en, String cs, String audience) {}
}
