package cz.mzk.vera.kramerius_link;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.link.CanonicalAnswer;
import cz.mzk.vera.plugin.link.CanonicalInput;
import cz.mzk.vera.plugin.link.Link;
import cz.mzk.vera.plugin.link.LinkRefused;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// PLG-api-kinds: Link.
public final class KrameriusLink implements Link {
    private static final Pattern PID = Pattern.compile(
            "uuid:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}",
            Pattern.CASE_INSENSITIVE);

    @Override
    public CanonicalAnswer canonical(PluginContext context, CanonicalInput input) {
        String pasted = input.pasted() == null ? "" : input.pasted().trim();
        String base = context.configuration().getOrDefault("base_url", "").trim().replaceAll("/+$", "");
        if (base.isEmpty()) {
            throw new LinkRefused("not_this_registry", "This Kramerius instance has no viewer address.");
        }
        Matcher matcher = PID.matcher(pasted);
        if (!matcher.find()) {
            throw new LinkRefused("malformed", "The address does not contain a valid Kramerius PID.");
        }
        String pid = matcher.group().toLowerCase(Locale.ROOT);
        if (!pasted.equalsIgnoreCase(matcher.group()) && !pasted.startsWith(base + "/")) {
            throw new LinkRefused("not_this_registry", "The address belongs to another registry.");
        }
        return new CanonicalAnswer(base + "/view/" + pid, "Kramerius");
    }
}
