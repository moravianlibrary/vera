package cz.mzk.vera.plugins.aleph_oai_catalog_adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.plugin.catalog.CatalogAdapterRefused;
import cz.mzk.vera.plugin.catalog.ChangesInput;
import cz.mzk.vera.plugin.catalog.ReadInput;
import cz.mzk.vera.plugin.catalog.ReadLinkInput;
import cz.mzk.vera.plugin.catalog.ReparseInput;
import cz.mzk.vera.plugin.catalog.SyncAnswer;
import cz.mzk.vera.plugin.catalog.SyncInput;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class AlephOaiCatalogAdapterTests {
    private final AlephOaiCatalogAdapter adapter = new AlephOaiCatalogAdapter();
    private final Path recorded = Path.of(System.getProperty("vera.recorded.dir"));

    static Stream<Arguments> pageCounts() {
        return Stream.of(
                Arguments.of("179 s.", "179"), Arguments.of("38 stran", "38"), Arguments.of("203 stran", "203"),
                Arguments.of("15 nečíslovaných stran :", "15"),
                Arguments.of("[50] s. ;", "50"), Arguments.of("[8] s. :", "8"), Arguments.of("[4] s.", "4"),
                Arguments.of("7 listů", "14"), Arguments.of("1 list. ;", "2"), Arguments.of("1 slož. list.", "2"),
                Arguments.of("S. 524-529.", "6"), Arguments.of("s. 95-168, 2 příl.", "74"),
                Arguments.of("s. 51-58", "8"), Arguments.of("1 mapa :", "2"),
                Arguments.of("106 s. 4 s. barev. příl. ;", "110"),
                Arguments.of("53 s., [4] l. obr. příl. :", "61"),
                Arguments.of("114 s., [8] s. obrazových příloh ;", "122"),
                Arguments.of("XII, 245 s.", "257"), Arguments.of("xxxii, 748 s. ;", "780"),
                Arguments.of("xvi, 279 s. :", "295"), Arguments.of("3 sv.", null),
                Arguments.of("7 sv.", null), Arguments.of("^^^sv. ;", null),
                Arguments.of("1 nestránkovaný sv.", null), Arguments.of("1 sv. (nestránkováno)", null),
                Arguments.of("1 svazek (nestránkováno) :", null), Arguments.of("Nestr.", null),
                Arguments.of("Nestr. ;", null), Arguments.of("Přeruš. str.", null),
                Arguments.of("28 cm", null), Arguments.of("1, 36 vol. listů v obalu", "72"));
    }

    @ParameterizedTest
    @MethodSource("pageCounts")
    void parsesCataloguedExtent(String extent, String expected) {
        assertThat(adapter.pageCount(extent)).isEqualTo(expected);
    }

    @Test
    void readsPageCountsFromAtLeastNinetyFivePercentOfRealExtents() throws Exception {
        try (var input = getClass().getResourceAsStream("/l137-extents.json")) {
            List<String> applicable = new ArrayList<>();
            List<String> misses = new ArrayList<>();
            for (String line : new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
                var match = Pattern.compile("\\\"extent\\\": \\\"(.*)\\\"").matcher(line.trim());
                if (!match.matches()) continue;
                String extent = match.group(1);
                if (extent.matches("(?is).*\\d+.*(?:s\\.|p\\.|stran|list|l\\.|map).*")) {
                    applicable.add(extent);
                    if (adapter.pageCount(extent) == null) misses.add(extent);
                }
            }
            assertThat(misses).as("misses among %d real extents", applicable.size())
                    .withFailMessage("Parsed %d of %d; misses: %s", applicable.size() - misses.size(),
                            applicable.size(), misses)
                    .hasSizeLessThanOrEqualTo((int) Math.floor(applicable.size() * 0.05));
        }
    }

    @Property(tries = 120)
    void mutatedRecordedOaiAndMarcAnswersReturnPluginOutcomes(@ForAll("mutationOffsets") int offset,
            @ForAll("mutationKinds") int kind) throws Exception {
        byte[] source = Files.readAllBytes(recorded.resolve("aleph/MZK01-000067431.xml"));
        byte[] mutated = mutate(source, offset, kind);
        try {
            adapter.read(context(new FakeHttp(recorded, null, mutated)), new ReadInput("MZK01-000067431"));
        } catch (CatalogAdapterRefused | PluginUnavailable expected) {
            // Malformed XML and MARC are represented by the catalog adapter's declared outcomes.
        }
    }

    @Provide net.jqwik.api.Arbitrary<Integer> mutationOffsets() {
        return Arbitraries.integers().between(0, 20_000);
    }

    @Provide net.jqwik.api.Arbitrary<Integer> mutationKinds() {
        return Arbitraries.integers().between(0, 5);
    }

    private byte[] mutate(byte[] source, int offset, int kind) {
        int at = Math.min(offset, source.length);
        return switch (kind) {
            case 0 -> java.util.Arrays.copyOf(source, at);
            case 1 -> {
                byte[] changed = source.clone();
                if (changed.length > 0) changed[Math.min(at, changed.length - 1)] ^= (byte) 0xff;
                yield changed;
            }
            case 2 -> new byte[0];
            case 3 -> "not XML".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            case 4 -> (" ".repeat(30_000) + new String(source, java.nio.charset.StandardCharsets.UTF_8))
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            default -> "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><GetRecord><record><header><identifier>oai:aleph.mzk.cz:MZK01-000067431</identifier></header><metadata/></record></GetRecord></OAI-PMH>"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        };
    }

    @Test
    void reads996HoldingNotesAndKeepsThemGroupedByUnit() {
        String marc = "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><GetRecord><record><header/>"
                + "<metadata><record xmlns=\"http://www.loc.gov/MARC21/slim\"><leader>00000nas a2200000</leader>"
                + "<datafield tag=\"245\"><subfield code=\"a\">Example title</subfield></datafield>"
                + "<datafield tag=\"996\"><subfield code=\"v\">2</subfield><subfield code=\"p\">dar ; nelze digi.</subfield></datafield>"
                + "<datafield tag=\"996\"><subfield code=\"v\">3</subfield><subfield code=\"p\">volně</subfield></datafield>"
                + "</record></metadata></record></GetRecord></OAI-PMH>";
        var answer = adapter.read(context(new FakeHttp(recorded, null, marc.getBytes(java.nio.charset.StandardCharsets.UTF_8))),
                new ReadInput("MZK01-000000001"));
        assertThat(answer.propertiesByUnit()).containsOnlyKeys("2", "3");
        assertThat(answer.propertiesByUnit().get("2").get("holding_note"))
                .isEqualTo(List.of("dar ; nelze digi."));
        assertThat(answer.propertiesByUnit().get("3").get("holding_note")).isEqualTo(List.of("volně"));
        assertThat(answer.properties().get("holding_note")).isEqualTo(List.of("dar ; nelze digi.", "volně"));
    }

    @Test
    void readsEveryRecordedRecordAndMatchesHandCountedUnits() throws Exception {
        List<String> ids = Files.readAllLines(recorded.resolve("records.psv")).stream()
                .filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(line -> line.split("\\|", -1)[0]).toList();
        FakeHttp http = new FakeHttp(recorded, null);
        TestContext context = context(http);
        for (String id : ids) {
            var answer = adapter.read(context, new ReadInput(id));
            assertThat(answer.catalogId()).isEqualTo(id);
            assertThat(answer.source()).contains("<marc:record").contains("<marc:leader");
            assertThat(answer.sourceFormat()).isEqualTo("marcxml");
            assertThat(answer.fields().get("title")).as(id).isNotNull();
            assertThat(answer.fields()).containsKeys("identifiers", "barcodes", "shelfMarks");
            assertThat(answer.fields().get("shelfMarks")).isInstanceOf(Map.class);
            assertThat(answer.fields().get("barcodes")).isInstanceOf(Map.class);
            var xml = Files.readString(recorded.resolve("aleph").resolve(id + ".xml"));
            assertThat(answer.source()).contains("<marc:record").contains("<marc:leader");
            assertThat(answer.sourceFormat()).isEqualTo("marcxml");
            int volumeCount = distinctSubfieldValues(xml, "v");
            int barcodeCount = distinctSubfieldValues(xml, "b");
            if (volumeCount == 0) assertThat(answer.units()).as(id + " no volumes").isNull();
            else assertThat(answer.units()).as(id + " unit volumes").hasSize(volumeCount);
            assertThat(((Map<?, ?>) answer.fields().get("barcodes")).size()).as(id + " barcodes").isEqualTo(barcodeCount);
        }
        try (var input = getClass().getResourceAsStream("/unit-counts.psv")) {
            for (String line : new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
                if (!line.isBlank() && !line.startsWith("#")) {
                    String[] expected = line.split("\\|", -1);
                    var answer = adapter.read(context, new ReadInput(expected[0]));
                    if (Integer.parseInt(expected[1]) == 0) assertThat(answer.units()).as(expected[0]).isNull();
                    else assertThat(answer.units()).as(expected[0] + " distinct volumes").hasSize(Integer.parseInt(expected[1]));
                    assertThat(((Map<?, ?>) answer.fields().get("barcodes")).size()).as(expected[0] + " barcodes")
                            .isEqualTo(Integer.parseInt(expected[2]));
                }
            }
        }
        assertThat(adapter.read(context, new ReadInput("MZK01-000302102")).fields()).doesNotContainKey("pageCount");
    }

    @Test
    void mapsNotFoundUnavailableAndMalformedResponses() {
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, "not-found")), new ReadInput("MZK01-999999999")))
                .isInstanceOf(CatalogAdapterRefused.class).hasMessage("not_found");
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, "503")), new ReadInput("MZK01-000001790")))
                .isInstanceOf(PluginUnavailable.class);
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, "truncated")), new ReadInput("MZK01-000001790")))
                .isInstanceOf(CatalogAdapterRefused.class).hasMessage("Malformed OAI-PMH response");
    }

    @Test
    void mapsOaiReadErrorsByTheirCode() throws Exception {
        for (String fixture : List.of("id-does-not-exist.xml", "cannot-disseminate-format.xml")) {
            byte[] body = readErrorFixture(fixture);
            assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, null, body)),
                    new ReadInput("MZK01-000001790"))).isInstanceOf(CatalogAdapterRefused.class)
                    .hasMessage("not_found");
        }
        byte[] error = readErrorFixture("bad-argument.xml");
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, null, error)),
                new ReadInput("MZK01-000001790"))).isInstanceOf(PluginUnavailable.class)
                .hasMessage("Aleph OAI answered badArgument");
        byte[] noHeader = readErrorFixture("no-header.xml");
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, null, noHeader)),
                new ReadInput("MZK01-000001790"))).isInstanceOf(CatalogAdapterRefused.class)
                .hasMessage("malformed");
        byte[] deleted = readErrorFixture("deleted-header.xml");
        assertThatThrownBy(() -> adapter.read(context(new FakeHttp(recorded, null, deleted)),
                new ReadInput("MZK01-000001790"))).isInstanceOf(CatalogAdapterRefused.class)
                .hasMessage("not_found");
    }

    private byte[] readErrorFixture(String name) throws Exception {
        try (var input = getClass().getResourceAsStream("/oai-read-errors/" + name)) {
            return input.readAllBytes();
        }
    }

    @Test
    void recognizesPastedLinksAndBareIds() {
        TestContext context = context(new FakeHttp(recorded, null));
        assertThat(adapter.readLink(context, new ReadLinkInput("https://vufind.mzk.cz/Record/MZK01-000067431")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("https://vufind.mzk.cz/Record/mzk.MZK01-000067431")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("https://vufind.mzk.cz/Record/mzk.MZK01-000067431#details")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("https://vufind.mzk.cz/Record/mzk.MZK01-000067431?query=title")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("https://aleph.mzk.cz/F?func=find-b&doc_number=000067431&base=MZK01")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("MZK01-000067431")).catalogId()).isEqualTo("MZK01-000067431");
        assertThat(adapter.readLink(context, new ReadLinkInput("000067431")).catalogId()).isEqualTo("MZK01-000067431");
        assertThatThrownBy(() -> adapter.readLink(context, new ReadLinkInput("https://vufind.mzk.cz/Record/mzk.MZK03-000067431"))).isInstanceOf(CatalogAdapterRefused.class);
        assertThatThrownBy(() -> adapter.readLink(context, new ReadLinkInput("not a record"))).isInstanceOf(CatalogAdapterRefused.class);
    }

    @Test
    void recognizesPastedLinkWithARecordTemplateAndTheBuiltInDefault() {
        TestContext template = new TestContext(new FakeHttp(recorded, null), Map.of(
                "oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK01",
                "opac_url", "https://vufind.mzk.cz", "record_url", "https://vufind.mzk.cz/Record/{catalogId}"));
        assertThat(adapter.readLink(template, new ReadLinkInput(
                "https://vufind.mzk.cz/Record/mzk.MZK01-000067431")).catalogId())
                .isEqualTo("MZK01-000067431");
        TestContext fallback = new TestContext(new FakeHttp(recorded, null), Map.of(
                "oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK01",
                "opac_url", "https://vufind.mzk.cz"));
        assertThat(adapter.readLink(fallback, new ReadLinkInput(
                "https://vufind.mzk.cz/Record/mzk.MZK01-000067431")).catalogId())
                .isEqualTo("MZK01-000067431");
    }

    @Test
    void followsResumptionTokenAndReturnsNewestDatestamp() {
        FakeHttp http = new FakeHttp(recorded, null);
        http.pages = List.of(oaiPage("<header><identifier>oai:aleph.mzk.cz:MZK01-000000001</identifier><datestamp>2026-01-01</datestamp></header>", "next"),
                oaiPage("<header status=\"deleted\"><identifier>oai:aleph.mzk.cz:MZK01-000000002</identifier><datestamp>2026-02-01</datestamp></header>", ""));
        var result = adapter.changes(context(http), new ChangesInput("2025-12-01"));
        assertThat(result.catalogIds()).containsExactly("MZK01-000000001", "MZK01-000000002");
        assertThat(result.nextCursor()).isEqualTo("2026-02-01");
    }

    @Test
    void readHasTheFakeRecordFieldNamesAndKinds() {
        var answer = adapter.read(context(new FakeHttp(recorded, null)), new ReadInput("MZK01-000061502"));
        assertThat(answer.fields()).containsKeys("title", "identifiers", "shelfMarks", "barcodes",
                "materialType", "shelfMark", "pageCount");
        assertThat(answer.fields().get("title")).isInstanceOf(String.class);
        assertThat(answer.fields().get("identifiers")).isInstanceOf(List.class);
        assertThat(answer.fields().get("shelfMarks")).isInstanceOf(Map.class);
        assertThat(answer.fields().get("barcodes")).isInstanceOf(Map.class);
        assertThat(answer.mirror()).isNotNull();
        assertThat(answer.mirror().source()).isEqualTo(answer.source());
        assertThat(answer.mirror().sourceFormat()).isEqualTo(answer.sourceFormat());
    }

    // PLG-api-mirror: the first pass reads the base's full set page by page and keeps what VERA reads.
    @Test
    void syncReadsTheFullSetPageByPageAndKeepsWhatVeraReads() {
        FakeHttp http = new FakeHttp(recorded, null);
        TestContext mzk03 = new TestContext(http, Map.of("oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK03"));

        var first = adapter.sync(mzk03, new SyncInput(null));
        assertThat(http.queries.get(0)).contains("verb=ListRecords").contains("metadataPrefix=marc21")
                .contains("set=MZK03-VDK").doesNotContain("from=");
        assertThat(first.hasMore()).isTrue();
        assertThat(first.keep()).isNotEmpty().allSatisfy(keep -> {
            assertThat(keep.catalogId()).startsWith("MZK03-");
            assertThat(keep.title()).isNotBlank();
            assertThat(keep.record()).containsKeys("catalogId", "title", "type", "units", "identifiers",
                    "barcodes", "shelfMarks");
            assertThat(keep.record().get("type")).isIn("Monograph", "Periodical", "Map", "Notated music",
                    "Manuscript", "Graphic", "Computer file", "Sound recording", "Projected medium");
            assertThat(keep.text()).contains(keep.title());
        });
        assertThat(first.keep().size() + first.drop().size()).isEqualTo(30);
        assertThat(first.nextCursor()).matches("resume:\\d{4}-\\d{2}-\\d{2}T[^|]+\\|.*MZK03-VDK.*");

        var second = adapter.sync(mzk03, new SyncInput(first.nextCursor()));
        assertThat(http.queries.get(1)).contains("verb=ListRecords").contains("resumptionToken=")
                .doesNotContain("set=").doesNotContain("metadataPrefix");
        assertThat(second.keep()).isNotEmpty();
        assertThat(second.keep()).extracting(keep -> keep.catalogId())
                .doesNotContainAnyElementsOf(first.keep().stream().map(keep -> keep.catalogId()).toList());
        var kept = first.keep().getFirst();
        assertThat(kept.source()).contains("<marc:record").contains("<marc:leader");
        assertThat(kept.sourceFormat()).isEqualTo("marcxml");
        assertThat(adapter.reparse(mzk03, new ReparseInput(kept.catalogId(), kept.source(), kept.sourceFormat())))
                .isEqualTo(kept);
    }

    @Test
    void syncKeepsPageCountFromTheSameThreeHundredSubfieldAsRead() {
        FakeHttp http = new FakeHttp(recorded, null);
        String marc = "<record xmlns=\"http://www.loc.gov/MARC21/slim\">"
                + "<leader>00000nam a2200000 i 4500</leader>"
                + "<controlfield tag=\"008\">230101s2023    xxu                 eng  </controlfield>"
                + "<datafield tag=\"245\"><subfield code=\"a\">A title</subfield></datafield>"
                + "<datafield tag=\"300\"><subfield code=\"a\">123 p. : ill.</subfield></datafield>"
                + "</record>";
        http.pages = List.of(listRecords("<record><header><identifier>oai:aleph.mzk.cz:MZK01-000000123</identifier>"
                + "<datestamp>2026-12-01T10:00:00Z</datestamp></header><metadata>" + marc
                + "</metadata></record>", ""));

        var sync = adapter.sync(context(http), new SyncInput("from:2026-11-30T00:00:00Z"));

        assertThat(sync.keep()).hasSize(1);
        assertThat(sync.keep().getFirst().record()).containsEntry("pageCount", "123");
    }

    @Test
    void readMirrorMatchesSyncForARecordedRecord() throws Exception {
        String catalogId = "MZK01-000061502";
        String recordedRead = Files.readString(recorded.resolve("aleph").resolve(catalogId + ".xml"));
        String record = recordedRead.substring(recordedRead.indexOf("<record>"),
                recordedRead.lastIndexOf("</record>") + "</record>".length());
        String page = "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><ListRecords>"
                + record + "</ListRecords></OAI-PMH>";
        FakeHttp http = new FakeHttp(recorded, null);
        http.pages = List.of(page);
        TestContext context = context(http);
        SyncAnswer.Keep synced = adapter.sync(context, new SyncInput(null)).keep().getFirst();
        SyncAnswer.Keep readMirror = adapter.read(context, new ReadInput(catalogId)).mirror();

        assertThat(readMirror).isEqualTo(synced);
        assertThat(readMirror.record()).isEqualTo(synced.record());
        assertThat(readMirror.title()).isEqualTo(synced.title());
        assertThat(readMirror.record().get("type")).isEqualTo(synced.record().get("type"));
        assertThat(readMirror.units()).isEqualTo(synced.units());
        assertThat(readMirror.identifiers()).isEqualTo(synced.identifiers());
        assertThat(readMirror.text()).isEqualTo(synced.text());
    }

    @Test
    void theLastPageOfAPassDropsDeletedRecordsAndGoesOnFromTheNewestDatestamp() {
        FakeHttp http = new FakeHttp(recorded, null);
        http.pages = List.of(listRecords(
                "<record><header status=\"deleted\"><identifier>oai:aleph.mzk.cz:MZK01-000000002</identifier>"
                        + "<datestamp>2026-11-24T10:00:00Z</datestamp></header></record>"
                        + "<record><header status=\"deleted\"><identifier>oai:aleph.mzk.cz:MZK03-000000009</identifier>"
                        + "<datestamp>2026-11-25T10:00:00Z</datestamp></header></record>", ""));

        var last = adapter.sync(context(http), new SyncInput("resume:2026-11-20T08:00:00Z|token-1"));

        assertThat(last.drop()).containsExactly("MZK01-000000002");
        assertThat(last.keep()).isEmpty();
        assertThat(last.hasMore()).isFalse();
        assertThat(last.nextCursor()).isEqualTo("from:2026-11-24T10:00:00Z");
    }

    @Test
    void laterPassesReadWhatChangedSinceTheCursor() {
        FakeHttp http = new FakeHttp(recorded, null);
        var changed = adapter.sync(context(http), new SyncInput("from:2026-11-24T00:00:00Z"));
        assertThat(http.queries.get(0)).contains("set=MZK01-VDK").contains("from=2026-11-24T00%3A00%3A00Z");
        assertThat(changed.keep()).isNotEmpty().allSatisfy(keep -> assertThat(keep.catalogId()).startsWith("MZK01-"));

        FakeHttp quiet = new FakeHttp(recorded, null);
        quiet.pages = List.of("<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\">"
                + "<error code=\"noRecordsMatch\">none</error></OAI-PMH>");
        var nothing = adapter.sync(context(quiet), new SyncInput("from:2026-11-25T00:00:00Z"));
        assertThat(nothing.keep()).isEmpty();
        assertThat(nothing.hasMore()).isFalse();
        assertThat(nothing.nextCursor()).isEqualTo("from:2026-11-25T00:00:00Z");
    }

    @Test
    void aConfiguredSetIsTheOneMirrored() {
        FakeHttp http = new FakeHttp(recorded, null);
        http.pages = List.of(listRecords("", ""));
        adapter.sync(new TestContext(http, Map.of("oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK01",
                "set", "MZK01-VUFIND")), new SyncInput(null));
        assertThat(http.queries.get(0)).contains("set=MZK01-VUFIND");
    }

    private String listRecords(String records, String token) {
        return "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><ListRecords>" + records
                + "<resumptionToken>" + token + "</resumptionToken></ListRecords></OAI-PMH>";
    }

    private int distinctSubfieldValues(String xml, String code) throws Exception {
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        var document = factory.newDocumentBuilder().parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
        var fields = document.getElementsByTagNameNS("http://www.loc.gov/MARC21/slim", "datafield");
        java.util.Set<String> values = new java.util.HashSet<>();
        for (int i = 0; i < fields.getLength(); i++) {
            var field = (org.w3c.dom.Element) fields.item(i);
            if (!"996".equals(field.getAttribute("tag"))) continue;
            var subs = field.getElementsByTagNameNS("http://www.loc.gov/MARC21/slim", "subfield");
            for (int j = 0; j < subs.getLength(); j++) {
                var sub = (org.w3c.dom.Element) subs.item(j);
                if (code.equals(sub.getAttribute("code")) && !sub.getTextContent().isBlank()) {
                    values.add(sub.getTextContent().trim());
                }
            }
        }
        return values.size();
    }

    private String oaiPage(String headers, String token) {
        return "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><ListIdentifiers>" + headers
                + "<resumptionToken>" + token + "</resumptionToken></ListIdentifiers></OAI-PMH>";
    }

    private TestContext context(FakeHttp http) { return new TestContext(http); }

    private static final class TestContext implements PluginContext {
        private final PluginHttp http;
        private final Map<String, String> configuration;
        TestContext(PluginHttp http) {
            this(http, Map.of("oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK01",
                    "opac_url", "https://vufind.mzk.cz",
                    "record_url", "https://vufind.mzk.cz/Record/{catalogId}"));
        }
        TestContext(PluginHttp http, Map<String, String> configuration) { this.http = http; this.configuration = configuration; }
        public String instanceId() { return "test"; }
        public Map<String, String> configuration() { return configuration; }
        public Map<String, String> secrets() { return Map.of(); }
        public PluginHttp http() { return http; }
        public System.Logger logger() { return System.getLogger("test"); }
        public Clock clock() { return Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC); }
        public cz.mzk.vera.plugin.LocalPasswords localPasswords() { throw new UnsupportedOperationException(); }
    }

    private static final class FakeHttp implements PluginHttp {
        private final Path recorded;
        private final String fault;
        private final byte[] responseBody;
        List<String> pages;
        int page;
        final List<String> queries = new ArrayList<>();
        FakeHttp(Path recorded, String fault) { this(recorded, fault, null); }
        FakeHttp(Path recorded, String fault, byte[] responseBody) { this.recorded = recorded; this.fault = fault; this.responseBody = responseBody; }
        public Response send(Request request) {
            if (responseBody != null) return new Response(200, Map.of(), responseBody);
            if ("503".equals(fault)) return new Response(503, Map.of(), new byte[0]);
            if ("truncated".equals(fault)) return response("<OAI-PMH>");
            String query = request.uri().getRawQuery();
            queries.add(query);
            query = request.uri().getQuery();
            if (query != null && query.contains("ListRecords")) {
                if (pages != null) return response(pages.get(page++));
                String file = query.contains("resumptionToken=") ? "MZK03-VDK.2.xml"
                        : query.contains("from=") ? "MZK01-VDK.from.xml" : "MZK03-VDK.1.xml";
                try { return response(Files.readString(recorded.resolve("aleph-sync").resolve(file))); }
                catch (Exception e) { throw new IllegalStateException(e); }
            }
            if (query != null && query.contains("ListIdentifiers")) {
                if (pages != null) return response(pages.get(page++));
                return response(oai("<error code=\"noRecordsMatch\">none</error>"));
            }
            if ("not-found".equals(fault)) return response(oai("<error code=\"idDoesNotExist\">missing</error>"));
            String identifier = java.util.Arrays.stream(query.split("&"))
                    .map(part -> part.split("=", 2))
                    .filter(parts -> parts.length == 2 && parts[0].equals("identifier"))
                    .map(parts -> java.net.URLDecoder.decode(parts[1], java.nio.charset.StandardCharsets.UTF_8))
                    .findFirst().orElse("");
            String id = identifier.substring("oai:aleph.mzk.cz:".length());
            try { return response(Files.readString(recorded.resolve("aleph").resolve(id + ".xml"))); }
            catch (Exception e) { return response(oai("<error code=\"idDoesNotExist\">missing</error>")); }
        }
        private Response response(String body) { return new Response(200, Map.of(), body.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        private String oai(String body) { return "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\">" + body + "</OAI-PMH>"; }
    }

    @Test
    void checkRefusesAddressesThatAreNotWebAddresses() {
        var adapter = new AlephOaiCatalogAdapter();
        org.junit.jupiter.api.Assertions.assertTrue(adapter.check(java.util.Map.of(
                "oai_url", "https://aleph.mzk.cz/OAI", "base", "MZK01",
                "record_url", "https://vufind.mzk.cz/Record/{catalogId}")).isEmpty());
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("oai_url"), adapter.check(java.util.Map.of(
                "oai_url", "aleph.mzk.cz/OAI", "opac_url", "https://vufind.mzk.cz",
                "record_url", "https://vufind.mzk.cz/Record/{catalogId}")).stream()
                .map(cz.mzk.vera.plugin.ConfigurationError::key).toList());
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("record_url"), adapter.check(java.util.Map.of(
                "oai_url", "https://aleph.mzk.cz/OAI", "record_url", "https://vufind.mzk.cz/Record/")).stream()
                .map(cz.mzk.vera.plugin.ConfigurationError::key).toList());
    }
}
