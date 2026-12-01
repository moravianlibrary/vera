package cz.mzk.vera.plugins.priority_then_mix;

import cz.mzk.vera.plugin.ConfigurationCheck;
import cz.mzk.vera.plugin.ConfigurationError;
import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.listgenerator.GenerateAnswer;
import cz.mzk.vera.plugin.listgenerator.GenerateInput;
import cz.mzk.vera.plugin.listgenerator.ListGenerator;
import cz.mzk.vera.plugin.listgenerator.ShortfallCause;
import cz.mzk.vera.plugin.records.Iteration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

// PLAN-generate: allocate by priority, then request age, within the intention's mix; each share
// as close to its goal as whole documents allow, leaning over or under by `overfill`
// (PLAN-generate-fit).
public final class PriorityThenMix implements ListGenerator, ConfigurationCheck {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.US);

    @Override
    public GenerateAnswer generate(PluginContext context, GenerateInput input) {
        double overfill = overfill(context.configuration().get("overfill"));
        List<GenerateInput.PoolItem> pool = orderedPool(input.pool(), context.configuration().get("order"));
        List<GenerateAnswer.Pick> picks = new ArrayList<>();
        Map<String, Integer> got = new HashMap<>();
        Map<String, Double> goals = new HashMap<>();
        Set<String> picked = new HashSet<>();
        int[] total = {input.members().stream().mapToInt(GenerateInput.Member::pages).sum()};
        for (GenerateInput.Leaf leaf : input.leaves()) {
            int current = input.members().stream()
                    .filter(member -> member.iteration().categoryId().equals(leaf.category().id()))
                    .mapToInt(GenerateInput.Member::pages).sum();
            got.put(leaf.category().id(), current);
            goals.put(leaf.category().id(), goal(input, leaf));
        }
        if (!input.hasMix()) {
            for (GenerateInput.PoolItem item : pool) {
                if (!fits(total[0], input.pages(), item.pages(), overfill)
                        || !allowed(input, item.iteration().categoryId())) {
                    continue;
                }
                picks.add(new GenerateAnswer.Pick(item.iteration().id(), reason(item, null)));
                total[0] += item.pages();
            }
            return new GenerateAnswer(List.copyOf(picks), 0, List.of());
        }
        for (GenerateInput.Leaf leaf : input.leaves()) {
            String id = leaf.category().id();
            double goal = goals.get(id);
            if (leaf.share() == null || leaf.share() == 0 || !allowed(input, id)) {
                continue;
            }
            for (GenerateInput.PoolItem item : pool) {
                if (item.iteration().categoryId().equals(id) && fits(got.get(id), goal, item.pages(), overfill)) {
                    take(item, null, picks, picked, got, total);
                }
            }
        }
        // PLAN-generate-mix: only a share whose own category ran out is short, and spread to others.
        List<GenerateInput.Leaf> shortLeaves = input.allocation() == null ? input.leaves().stream()
                .filter(leaf -> allowed(input, leaf.category().id()))
                .filter(leaf -> missing(leaf, got, goals) > 0 && !hasSupply(leaf, pool, picked))
                .sorted(Comparator.comparingDouble((GenerateInput.Leaf leaf) ->
                        missing(leaf, got, goals)).reversed()).toList() : List.of();
        int spreadCount = 0;
        for (GenerateInput.Leaf shortLeaf : shortLeaves) {
            double need = missing(shortLeaf, got, goals);
            List<GenerateInput.PoolItem> candidates = pool.stream()
                    .filter(item -> !picked.contains(item.iteration().id()))
                    .filter(item -> allowed(input, item.iteration().categoryId()))
                    .filter(item -> input.leaves().stream().anyMatch(leaf ->
                            leaf.category().id().equals(item.iteration().categoryId()) && leaf.share() != null
                                    && leaf.share() > 0))
                    .sorted(Comparator.comparingInt(item -> distance(input, shortLeaf, item.iteration())))
                    .toList();
            for (GenerateInput.PoolItem item : candidates) {
                if (fits(0, need, item.pages(), overfill)) {
                    take(item, shortLeaf, picks, picked, got, total);
                    need -= item.pages();
                    if (!item.iteration().categoryId().equals(shortLeaf.category().id())) {
                        spreadCount++;
                    }
                }
            }
        }
        List<GenerateAnswer.Shortfall> shortfalls = new ArrayList<>();
        for (GenerateInput.Leaf leaf : input.leaves()) {
            double missing = missing(leaf, got, goals);
            ShortfallCause cause = cause(missing, leaf.share(), allowed(input, leaf.category().id()),
                    hasSupply(leaf, pool, picked));
            if (cause != null) {
                shortfalls.add(new GenerateAnswer.Shortfall(leaf.category().id(),
                        (int) Math.round(missing), cause));
            }
        }
        return new GenerateAnswer(List.copyOf(picks), spreadCount, List.copyOf(shortfalls));
    }

    @Override
    public List<ConfigurationError> check(Map<String, String> configuration) {
        String value = configuration.get("overfill");
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            double parsed = Double.parseDouble(value.trim());
            if (Double.isFinite(parsed) && parsed >= 0) {
                return List.of();
            }
        } catch (NumberFormatException exception) {
            // Refused below.
        }
        return List.of(new ConfigurationError("overfill", Map.of(
                "en", "Enter 0 or more: 0 never goes over a goal, 1 takes whatever comes closest",
                "cs", "Zadejte 0 nebo více: 0 cíl nikdy nepřekročí, 1 vezme to, co je nejblíž")));
    }

    // PLAN-generate-fit: while under the goal, an item that stays within it is taken; one that goes
    // past it only when the pages over are fewer than `overfill` times the pages missing before it.
    static boolean fits(double filled, double goal, int pages, double overfill) {
        double missing = goal - filled;
        double over = filled + pages - goal;
        return missing > 0 && (over <= 0 || over < overfill * missing);
    }

    private List<GenerateInput.PoolItem> orderedPool(List<GenerateInput.PoolItem> pool, String order) {
        if (!"priority,asked".equals(order)) {
            throw new IllegalArgumentException("Unsupported list generator order.");
        }
        return pool;
    }

    private double overfill(String value) {
        try {
            double parsed = Double.parseDouble(value == null ? "" : value.trim());
            return Double.isFinite(parsed) && parsed >= 0 ? parsed : 1;
        } catch (NumberFormatException exception) {
            return 1;
        }
    }

    private double goal(GenerateInput input, GenerateInput.Leaf leaf) {
        double share = leaf.share() == null ? 0 : leaf.share();
        if (input.allocation() == null) {
            return input.pages() * share / 100;
        }
        GenerateInput.Node node = input.nodes().stream().filter(value -> value.id().equals(leaf.nodeId()))
                .findFirst().orElse(null);
        if (node == null || node.share() == null || node.share() == 0) {
            return 0;
        }
        return input.allocation().getOrDefault(node.id(), 0) * share / node.share();
    }

    private boolean allowed(GenerateInput input, String categoryId) {
        if (input.topCategoryIds().isEmpty()) {
            return true;
        }
        return input.leaves().stream().filter(leaf -> leaf.category().id().equals(categoryId))
                .anyMatch(leaf -> input.topCategoryIds().contains(leaf.topCategoryId()));
    }

    private double missing(GenerateInput.Leaf leaf, Map<String, Integer> got, Map<String, Double> goals) {
        return Math.max(0, goals.getOrDefault(leaf.category().id(), 0.0) - got.getOrDefault(leaf.category().id(), 0));
    }

    private boolean hasSupply(GenerateInput.Leaf leaf, List<GenerateInput.PoolItem> pool, Set<String> picked) {
        return pool.stream().anyMatch(item -> item.iteration().categoryId().equals(leaf.category().id())
                && !picked.contains(item.iteration().id()));
    }

    private int distance(GenerateInput input, GenerateInput.Leaf target, Iteration iteration) {
        GenerateInput.Leaf category = input.leaves().stream()
                .filter(leaf -> leaf.category().id().equals(iteration.categoryId())).findFirst().orElse(null);
        if (category == null) {
            return 2;
        }
        if (Objects.equals(category.category().parentId(), target.category().parentId())) {
            return 0;
        }
        return category.topCategoryId().equals(target.topCategoryId()) ? 1 : 2;
    }

    private void take(GenerateInput.PoolItem item, GenerateInput.Leaf covers,
            List<GenerateAnswer.Pick> picks, Set<String> picked, Map<String, Integer> got, int[] total) {
        picks.add(new GenerateAnswer.Pick(item.iteration().id(), reason(item, covers)));
        picked.add(item.iteration().id());
        total[0] += item.pages();
        got.merge(item.iteration().categoryId(), item.pages(), Integer::sum);
    }

    private Map<String, String> reason(GenerateInput.PoolItem item, GenerateInput.Leaf covers) {
        String day = LocalDate.parse(item.askedAt().substring(0, 10)).format(DAY);
        String reason = item.iteration().priority() + " priority · asked " + day;
        String czech = item.iteration().priority() + " priorita · požádáno " + day;
        if (covers != null && !covers.category().id().equals(item.iteration().categoryId())) {
            reason += " · covers " + covers.category().name();
            czech += " · pokrývá " + covers.category().name();
        }
        return Map.of("en", reason, "cs", czech);
    }

    // A share left under its goal while it still has items is as close as `overfill` allows, not short.
    private ShortfallCause cause(double missing, Double share, boolean allowed, boolean supply) {
        if (share == null) {
            return ShortfallCause.UNALLOCATED;
        }
        if (missing == 0) {
            return null;
        }
        if (!allowed) {
            return ShortfallCause.LEFT_OUT;
        }
        return supply ? null : ShortfallCause.NO_SUPPLY;
    }
}
