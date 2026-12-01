package cz.mzk.vera.plugins.priority_then_mix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.listgenerator.GenerateAnswer;
import cz.mzk.vera.plugin.listgenerator.GenerateInput;
import cz.mzk.vera.plugin.records.Category;
import cz.mzk.vera.plugin.records.Iteration;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

class PriorityThenMixTests {
    // PLAN-generate-fit: with overfill 0 a list never goes over the pages asked, spread included.
    @Property(tries = 200)
    void withoutOverfillAListNeverExceedsTheRequestOrRepeatsAnItem(@ForAll("pageCounts") int firstPages,
            @ForAll("pageCounts") int secondPages, @ForAll("pageCounts") int thirdPages,
            @ForAll("requestedPages") int requested) {
        GenerateInput input = input(true, requested, List.of(
                item("a", NORTH, "Normal", firstPages, "2026-05-01T00:00:00Z"),
                item("b", NORTH, "Normal", secondPages, "2026-05-02T00:00:00Z"),
                item("c", SOUTH, "Normal", thirdPages, "2026-05-03T00:00:00Z")));
        GenerateAnswer answer = new PriorityThenMix().generate(context("0", "priority,asked"), input);
        List<String> ids = answer.picks().stream().map(GenerateAnswer.Pick::iterationId).toList();
        assertEquals(ids.size(), ids.stream().distinct().count());
        int pages = ids.stream().mapToInt(id -> switch (id) {
            case "a" -> firstPages;
            case "b" -> secondPages;
            default -> thirdPages;
        }).sum();
        assertTrue(pages <= requested, () -> pages + " pages for " + requested + " requested");
    }

    // PLAN-generate-fit: once filled, no item left would still bring the list closer by its overfill.
    @Property(tries = 200)
    void noItemLeftOutWouldStillFit(@ForAll("itemPages") List<Integer> pages,
            @ForAll("requestedPages") int requested, @ForAll("overfills") double overfill) {
        List<GenerateInput.PoolItem> pool = new java.util.ArrayList<>();
        for (int index = 0; index < pages.size(); index++) {
            pool.add(item("i" + index, NORTH, "Normal", pages.get(index), "2026-05-01T00:00:00Z"));
        }
        GenerateAnswer answer = new PriorityThenMix().generate(
                context(String.valueOf(overfill), "priority,asked"), input(false, requested, pool));
        java.util.Set<String> picked = new java.util.HashSet<>();
        answer.picks().forEach(pick -> picked.add(pick.iterationId()));
        int total = pool.stream().filter(item -> picked.contains(item.iteration().id()))
                .mapToInt(GenerateInput.PoolItem::pages).sum();
        for (GenerateInput.PoolItem item : pool) {
            if (!picked.contains(item.iteration().id())) {
                assertFalse(PriorityThenMix.fits(total, requested, item.pages(), overfill),
                        () -> item.pages() + " pages would still fit " + total + " of " + requested);
            }
        }
    }

    @Test
    void overfillLeansOverOrUnder() {
        // 300 asked, 250 taken first; 90 more is 40 over against 50 missing.
        List<GenerateInput.PoolItem> pool = List.of(
                item("first", NORTH, "High", 250, "2026-05-01T00:00:00Z"),
                item("second", NORTH, "Normal", 90, "2026-05-02T00:00:00Z"));
        assertEquals(List.of("first"), ids(new PriorityThenMix().generate(context("0", "priority,asked"),
                input(false, 300, pool))));
        assertEquals(List.of("first", "second"), ids(new PriorityThenMix().generate(context("1", "priority,asked"),
                input(false, 300, pool))));
        // 400 more is 350 over: only a large overfill fills up that far.
        List<GenerateInput.PoolItem> large = List.of(pool.getFirst(),
                item("large", NORTH, "Normal", 400, "2026-05-02T00:00:00Z"));
        assertEquals(List.of("first"), ids(new PriorityThenMix().generate(context("1", "priority,asked"),
                input(false, 300, large))));
        assertEquals(List.of("first", "large"), ids(new PriorityThenMix().generate(context("100", "priority,asked"),
                input(false, 300, large))));
    }

    @Test
    void aTieIsNotTaken() {
        // 400 of 500, then 200 more: as far over as it was under.
        List<GenerateInput.PoolItem> pool = List.of(item("first", NORTH, "High", 400, "2026-05-01T00:00:00Z"),
                item("second", NORTH, "Normal", 200, "2026-05-02T00:00:00Z"));
        assertEquals(List.of("first"), ids(new PriorityThenMix().generate(context("1", "priority,asked"),
                input(false, 500, pool))));
    }

    @Test
    void checkRefusesAnOverfillBelowZeroOrNotANumber() {
        assertEquals(List.of(), new PriorityThenMix().check(Map.of("overfill", "1.5")));
        assertEquals("overfill", new PriorityThenMix().check(Map.of("overfill", "-1")).getFirst().key());
        assertEquals("overfill", new PriorityThenMix().check(Map.of("overfill", "lots")).getFirst().key());
    }

    @net.jqwik.api.Provide
    net.jqwik.api.Arbitrary<Integer> pageCounts() { return net.jqwik.api.Arbitraries.integers().between(1, 300); }

    @net.jqwik.api.Provide
    net.jqwik.api.Arbitrary<List<Integer>> itemPages() {
        return net.jqwik.api.Arbitraries.integers().between(1, 400).list().ofMinSize(1).ofMaxSize(12);
    }

    @net.jqwik.api.Provide
    net.jqwik.api.Arbitrary<Double> overfills() { return net.jqwik.api.Arbitraries.of(0.0, 0.5, 1.0, 2.0, 100.0); }

    @net.jqwik.api.Provide
    net.jqwik.api.Arbitrary<Integer> requestedPages() { return net.jqwik.api.Arbitraries.integers().between(100, 1000); }

    @Test
    void noMixUsesTheSuppliedPriorityThenAskedOrder() {
        GenerateInput input = input(false, 500, List.of(
                item("old-high", "00000005-0000-7000-8000-000000000001", "High", 200, "2026-05-02T00:00:00Z"),
                item("new-high", "00000005-0000-7000-8000-000000000001", "High", 200, "2026-05-20T00:00:00Z"),
                item("old-low", "00000005-0000-7000-8000-000000000001", "Low", 200, "2026-05-01T00:00:00Z")));

        GenerateAnswer answer = new PriorityThenMix().generate(context("1", "priority,asked"), input);

        assertEquals(List.of("old-high", "new-high"), answer.picks().stream()
                .map(GenerateAnswer.Pick::iterationId).toList());
    }

    @Test
    void aCorrectingAllocationFillsItsShareAndDoesNotSpread() {
        GenerateInput base = input(true, 1000, List.of(
                item("c1-fit", NORTH, "Normal", 550, "2026-05-01T00:00:00Z")));
        GenerateInput input = new GenerateInput(base.intention(), base.hasMix(), base.leaves(),
                base.nodes(), base.pool(), base.members(), base.pages(), base.topCategoryIds(), Map.of("top", 1000));

        GenerateAnswer answer = new PriorityThenMix().generate(context("1", "priority,asked"), input);

        assertEquals(List.of("c1-fit"), answer.picks().stream()
                .map(GenerateAnswer.Pick::iterationId).toList());
        assertEquals(0, answer.spreadCount());
        assertEquals("00000005-0000-7000-8000-000000000002", answer.shortfalls().getFirst().categoryId());
    }

    private static final String NORTH = "00000005-0000-7000-8000-000000000001";
    private static final String SOUTH = "00000005-0000-7000-8000-000000000002";

    private static List<String> ids(GenerateAnswer answer) {
        return answer.picks().stream().map(GenerateAnswer.Pick::iterationId).toList();
    }

    private GenerateInput input(boolean hasMix, int pages, List<GenerateInput.PoolItem> pool) {
        List<GenerateInput.Leaf> leaves = List.of(
                new GenerateInput.Leaf(new Category("00000005-0000-7000-8000-000000000001", "North", "top"), "top", 50.0, "top"),
                new GenerateInput.Leaf(new Category("00000005-0000-7000-8000-000000000002", "South", "top"), "top", 50.0, "top"));
        return new GenerateInput(new GenerateInput.ShapingIntention("00000007-0000-7000-8000-000000000004", "Overall output"), hasMix,
                leaves, List.of(new GenerateInput.Node("top", 100.0)), pool, List.of(), pages,
                List.of(), null);
    }

    private GenerateInput.PoolItem item(String id, String category, String priority, int pages, String askedAt) {
        Iteration iteration = new Iteration(id, "00000009-0000-7000-8000-000000000001", 1, "r1", category, priority, null,
                "Ready", null, null);
        return new GenerateInput.PoolItem(iteration, pages, askedAt);
    }

    private PluginContext context(String overfill, String order) {
        return new PluginContext() {
            @Override
            public String instanceId() { return "00000010-0000-7000-8000-000000000014"; }
            @Override
            public Map<String, String> configuration() { return Map.of("overfill", overfill, "order", order); }
            @Override
            public Map<String, String> secrets() { return Map.of(); }
            @Override
            public PluginHttp http() { throw new AssertionError("PriorityThenMix does not make HTTP calls"); }
            @Override
            public System.Logger logger() { return System.getLogger("test"); }
            @Override
            public Clock clock() { return Clock.systemUTC(); }
            @Override
            public LocalPasswords localPasswords() { throw new AssertionError("No local passwords are used"); }
        };
    }
}
