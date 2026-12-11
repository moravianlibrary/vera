package cz.mzk.vera.pluginhost;

import static cz.mzk.vera.db.tables.Tables.PLUGIN_IMPLEMENTATIONS;
import static cz.mzk.vera.db.tables.Tables.PLUGIN_INSTANCES;

import cz.mzk.vera.plugin.PluginContext;
import cz.mzk.vera.plugin.PluginHttp;
import cz.mzk.vera.plugin.LocalPasswords;
import cz.mzk.vera.plugin.PluginRefused;
import cz.mzk.vera.plugin.PluginUnavailable;
import cz.mzk.vera.pluginhost.InstalledPlugins;
import cz.mzk.vera.pluginhost.PluginLoader;
import java.time.Clock;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import cz.mzk.vera.telemetry.Telemetry;
import cz.mzk.vera.plugin.custody.Custody;
import cz.mzk.vera.plugin.custody.PlaceAnswer;
import cz.mzk.vera.plugin.custody.PlaceInput;
import cz.mzk.vera.plugin.restriction.Restriction;
import cz.mzk.vera.plugin.restriction.RestrictionCheckInput;
import cz.mzk.vera.plugin.restriction.RestrictionCheckAnswer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// B6; PLG-api-call; PLG-api-session; PLG-api-outcome; PLG-secrets.
@Component
public class PluginCalls {
    private static final Logger LOGGER = LoggerFactory.getLogger(PluginCalls.class);
    private static final Duration PLUGIN_TIMEOUT = Duration.ofSeconds(10); // 10 seconds is a placeholder.
    private static final Pattern TIMEOUT = Pattern.compile("^(\\d+)(ms|s|m)$");
    private static final Set<String> LANGUAGE_TEXTS = Set.of(
            "publicText", "internalText", "why", "seen", "label");

    private final DSLContext dsl;
    private final InstalledPlugins installed;
    private final PluginSessions sessions;
    private final Clock clock;
    private final ObservationRegistry observations;
    private final LocalPasswordSource localPasswords;
    private final Duration timeout;
    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    public PluginCalls(DSLContext dsl, InstalledPlugins installed, PluginSessions sessions, Clock clock,
            ObservationRegistry observations, LocalPasswordSource localPasswords) {
        this(dsl, installed, sessions, clock, observations, localPasswords, PLUGIN_TIMEOUT);
    }

    PluginCalls(DSLContext dsl, InstalledPlugins installed, PluginSessions sessions, Clock clock,
            ObservationRegistry observations, LocalPasswordSource localPasswords, Duration timeout) {
        this.dsl = dsl;
        this.installed = installed;
        this.sessions = sessions;
        this.clock = clock;
        this.observations = observations;
        this.localPasswords = localPasswords;
        this.timeout = timeout;
    }

    public <K, A> PluginOutcome<A> call(String instanceId, Class<K> kind, String operation,
            BiFunction<K, PluginContext, A> body) {
        return call(dsl, instanceId, kind, operation, body);
    }

    public <K, A> PluginOutcome<A> callCancellable(String instanceId, Class<K> kind, String operation,
            BooleanSupplier cancelled, BiFunction<K, PluginContext, A> body) {
        return call(dsl, instanceId, kind, operation, null, cancelled, body);
    }

    public boolean declaresOperation(String instanceId, Class<?> kind, String operation) {
        Record row = dsl.select(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID, PLUGIN_IMPLEMENTATIONS.VERSIONS)
                .from(PLUGIN_INSTANCES).join(PLUGIN_IMPLEMENTATIONS)
                .on(PLUGIN_IMPLEMENTATIONS.ID.eq(PLUGIN_INSTANCES.IMPLEMENTATION_ID))
                .where(PLUGIN_INSTANCES.ID.eq(instanceId).and(PLUGIN_INSTANCES.IS_ENABLED.isTrue())
                        .and(PLUGIN_INSTANCES.IS_DELETED.isFalse())).fetchOne();
        if (row == null) return false;
        JsonNode versions = mapper.readTree(row.get(PLUGIN_IMPLEMENTATIONS.VERSIONS).data());
        String version = versions.isArray() && !versions.isEmpty() ? versions.get(0).path("version").asString() : "";
        PluginLoader.LoadedPlugin plugin = installed.find(row.get(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID), version);
        if (plugin == null || plugin.kind() != kind) return false;
        for (JsonNode value : plugin.declaration().path("declares").path("operations")) {
            if (operation.equals(value.asString())) return true;
        }
        return false;
    }

    public <K, A> PluginOutcome<A> call(DSLContext source, String instanceId, Class<K> kind,
            String operation, BiFunction<K, PluginContext, A> body) {
        return call(source, instanceId, kind, operation, null, body);
    }

    // PLG-api-kinds: evaluates a draft against a record without reading or writing an instance row.
    public PlaceAnswer tryCustody(String implementationId, String version, Map<String, String> configuration,
            PlaceInput input) throws Exception {
        Record row = dsl.select(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID).from(PLUGIN_IMPLEMENTATIONS)
                .where(PLUGIN_IMPLEMENTATIONS.ID.eq(implementationId)).fetchOne();
        if (row == null) throw new IllegalArgumentException("No such plugin implementation.");
        PluginLoader.LoadedPlugin plugin = installed.find(row.get(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID), version);
        if (plugin == null || plugin.kind() != Custody.class) throw new IllegalArgumentException("Custody version is unavailable.");
        PluginHttp http = request -> { throw new cz.mzk.vera.plugin.PluginUnavailable("This preview does not use HTTP."); };
        PluginContext context = new CallContext(implementationId, Map.copyOf(configuration), Map.of(), http, clock,
                localPasswords.forInstance(implementationId), () -> false);
        return invoke(plugin, Custody.class.cast(plugin.implementation()), context, timeout, new AtomicLong(),
                (custody, callContext) -> custody.place(callContext, input));
    }

    public RestrictionCheckAnswer tryRestriction(String implementationId, String version,
            Map<String, String> configuration, RestrictionCheckInput input) throws Exception {
        Record row = dsl.select(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID).from(PLUGIN_IMPLEMENTATIONS)
                .where(PLUGIN_IMPLEMENTATIONS.ID.eq(implementationId)).fetchOne();
        if (row == null) throw new IllegalArgumentException("No such plugin implementation.");
        PluginLoader.LoadedPlugin plugin = installed.find(row.get(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID), version);
        if (plugin == null || plugin.kind() != Restriction.class) throw new IllegalArgumentException("Restriction version is unavailable.");
        PluginHttp http = request -> { throw new PluginUnavailable("This preview does not use HTTP."); };
        PluginContext context = new CallContext(implementationId, Map.copyOf(configuration), Map.of(), http, clock,
                localPasswords.forInstance(implementationId), () -> false);
        return invoke(plugin, Restriction.class.cast(plugin.implementation()), context, timeout, new AtomicLong(),
                (restriction, callContext) -> restriction.check(callContext, input));
    }

    public <K, A> PluginOutcome<A> call(DSLContext source, String instanceId, Class<K> kind,
            String operation, Duration callTimeout, BiFunction<K, PluginContext, A> body) {
        return call(source, instanceId, kind, operation, callTimeout, () -> false, body);
    }

    private <K, A> PluginOutcome<A> call(DSLContext source, String instanceId, Class<K> kind,
            String operation, Duration callTimeout, BooleanSupplier cancelled,
            BiFunction<K, PluginContext, A> body) {
        String kindName = kind.getSimpleName();
        Observation observation = Observation.createNotStarted("vera.plugin.call", observations)
                .lowCardinalityKeyValue("kind", kindName)
                .lowCardinalityKeyValue("operation", operation)
                .lowCardinalityKeyValue("instance", instanceId);
        String result = "unavailable";
        Span span = Telemetry.startPlugin(GlobalOpenTelemetry.getTracer("vera-backend"), instanceId, kindName);
        Scope spanScope = span.makeCurrent();
        observation.start();
        try {
            Record row = source.select(PLUGIN_INSTANCES.ID, PLUGIN_INSTANCES.CONFIGURATION, PLUGIN_INSTANCES.REQUEST_LIMIT,
                            PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID, PLUGIN_IMPLEMENTATIONS.VERSIONS)
                    .from(PLUGIN_INSTANCES)
                    .join(PLUGIN_IMPLEMENTATIONS)
                    .on(PLUGIN_INSTANCES.IMPLEMENTATION_ID.eq(PLUGIN_IMPLEMENTATIONS.ID))
                    .where(PLUGIN_INSTANCES.ID.eq(instanceId)
                            .and(PLUGIN_INSTANCES.IS_ENABLED.isTrue())
                            .and(PLUGIN_INSTANCES.IS_DELETED.isFalse()))
                    .fetchOne();
            if (row == null) {
                return unavailable(instanceId, kindName, operation);
            }

            JsonNode versions = mapper.readTree(row.get(PLUGIN_IMPLEMENTATIONS.VERSIONS).data());
            String version = versions.isArray() && !versions.isEmpty()
                    ? versions.get(0).path("version").asString()
                    : "";
            PluginLoader.LoadedPlugin plugin = installed.find(
                    row.get(PLUGIN_IMPLEMENTATIONS.DESCRIPTOR_ID), version);
            if (plugin == null || kind != plugin.kind()) {
                return unavailable(instanceId, kindName, operation);
            }

            JsonNode declaration = plugin.declaration();
            Map<String, String> configuration = new HashMap<>();
            Map<String, String> secrets = new HashMap<>();
            JsonNode values = mapper.readTree(row.get(PLUGIN_INSTANCES.CONFIGURATION).data());
            for (JsonNode field : declaration.path("configFields")) {
                String key = field.path("key").asString();
                JsonNode value = values.get(key);
                if (value == null || value.isNull()) {
                    continue;
                }
                if (field.path("isSecret").asBoolean()) {
                    secrets.put(key, value.asString());
                } else {
                    configuration.put(key, value.asString());
                }
            }

            Duration instanceTimeout = configuredTimeout(values, timeout);
            AtomicLong waited = new AtomicLong();
            JsonNode limit = row.get(PLUGIN_INSTANCES.REQUEST_LIMIT) == null ? null
                    : mapper.readTree(row.get(PLUGIN_INSTANCES.REQUEST_LIMIT).data());
            PluginHttp http = sessions.http(instanceId, RequestLimit.of(limit), instanceTimeout, waited);
            PluginContext context = new CallContext(
                    instanceId, Map.copyOf(configuration), Map.copyOf(secrets), http, clock,
                    localPasswords.forInstance(instanceId), cancelled);
            K implementation = kind.cast(plugin.implementation());
            Duration effectiveTimeout = callTimeout == null ? instanceTimeout : callTimeout;
            if ("prepare".equals(operation) && "Validation".equals(kindName)) {
                effectiveTimeout = preparationTimeout(configuration.get("wait"), effectiveTimeout);
            }
            A answer = invoke(plugin, implementation, context, effectiveTimeout, waited, body);
            if (answer == null) {
                LOGGER.error("Plugin fault instance={} kind={} operation={} returned a null answer",
                        instanceId, kindName, operation);
                return new PluginOutcome.Unavailable<>("Plugin returned no answer.");
            }
            if (!hasEnglishText(mapper.valueToTree(answer))) {
                LOGGER.error("Plugin fault instance={} kind={} operation={} answer has a text without English",
                        instanceId, kindName, operation);
                return new PluginOutcome.Unavailable<>("Plugin answer omitted English text.");
            }
            result = "answered";
            return new PluginOutcome.Answered<>(answer);
        } catch (PluginRefused refused) {
            result = "refused";
            return new PluginOutcome.Refused<>(refused.code(), refused.message());
        } catch (PluginUnavailable unavailable) {
            result = "unavailable";
            return new PluginOutcome.Unavailable<>(unavailable.getMessage());
        } catch (TimeoutException exception) {
            return unavailable(instanceId, kindName, operation);
        } catch (Throwable fault) {
            // OBS-who: the class says what failed; its message may carry record contents. A linkage
            // error's message is only the class the package could not find, which is what to fix.
            LOGGER.error("Plugin fault instance={} kind={} operation={} fault={}{}",
                    instanceId, kindName, operation, fault.getClass().getName(),
                    fault instanceof LinkageError ? " (" + fault.getMessage() + ")" : "");
            return new PluginOutcome.Unavailable<>(fault.getMessage());
        } finally {
            observation.lowCardinalityKeyValue("outcome", result).stop();
            Telemetry.finishPlugin(span, result);
            spanScope.close();
        }
    }

    private boolean hasEnglishText(JsonNode node) {
        if (node.isObject()) {
            var fields = node.properties().iterator();
            while (fields.hasNext()) {
                var field = fields.next();
                JsonNode value = field.getValue();
                if (LANGUAGE_TEXTS.contains(field.getKey())) {
                    if (value.isNull() && field.getKey().equals("publicText")) continue;
                    if (!value.isObject() || !value.path("en").isString()
                            || value.path("en").asString().isBlank()) return false;
                    var languages = value.properties().iterator();
                    while (languages.hasNext()) {
                        JsonNode text = languages.next().getValue();
                        if (!text.isString() || text.asString().isBlank()) return false;
                    }
                }
                if (!hasEnglishText(value)) return false;
            }
        } else if (node.isArray()) {
            for (JsonNode value : node) if (!hasEnglishText(value)) return false;
        }
        return true;
    }

    // An instance's own timeout setting, else the host's default for every call.
    static Duration configuredTimeout(JsonNode values, Duration fallback) {
        JsonNode configured = values.get("timeout");
        if (configured == null || !configured.isString()) return fallback;
        Matcher matcher = TIMEOUT.matcher(configured.asString());
        if (!matcher.matches()) return fallback;
        long amount;
        try {
            amount = Long.parseLong(matcher.group(1));
        } catch (NumberFormatException invalid) {
            return fallback;
        }
        return switch (matcher.group(2)) {
            case "ms" -> Duration.ofMillis(amount);
            case "s" -> Duration.ofSeconds(amount);
            case "m" -> Duration.ofMinutes(amount);
            default -> fallback;
        };
    }

    static Duration preparationTimeout(String configuredWait, Duration fallback) {
        Duration wait = Duration.ofMinutes(10);
        if (configuredWait != null) {
            Matcher matcher = TIMEOUT.matcher(configuredWait);
            if (matcher.matches()) {
                try {
                    long amount = Long.parseLong(matcher.group(1));
                    wait = switch (matcher.group(2)) {
                        case "ms" -> Duration.ofMillis(amount);
                        case "s" -> Duration.ofSeconds(amount);
                        case "m" -> Duration.ofMinutes(amount);
                        default -> wait;
                    };
                } catch (ArithmeticException | NumberFormatException ignored) {
                    // The plugin reports invalid or excessive wait values through its normal failure path.
                }
            }
        }
        try {
            Duration required = wait.multipliedBy(2).plusMinutes(2);
            return required.compareTo(fallback) > 0 ? required : fallback;
        } catch (ArithmeticException tooLong) {
            return fallback;
        }
    }

    private <K, A> A invoke(PluginLoader.LoadedPlugin plugin, K implementation,
            PluginContext context, Duration callTimeout, AtomicLong waited, BiFunction<K, PluginContext, A> body)
            throws InterruptedException, TimeoutException, PluginUnavailable {
        var executor = Executors.newVirtualThreadPerTaskExecutor();
        try {
            var future = executor.submit(Context.current().wrap(() -> {
                Thread.currentThread().setContextClassLoader(plugin.classLoader());
                return body.apply(implementation, context);
            }));
            try {
                return await(future, callTimeout, waited);
            } catch (ExecutionException failed) {
                Throwable cause = failed.getCause();
                if (cause instanceof RuntimeException runtime) {
                    throw runtime;
                }
                if (cause instanceof Error error) {
                    throw error;
                }
                throw new PluginUnavailable("Plugin call failed.", cause);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    static <A> A await(Future<A> future, Duration callTimeout)
            throws InterruptedException, ExecutionException, TimeoutException {
        return await(future, callTimeout, new AtomicLong());
    }

    // PLG-api-session: what the call waited for its session's room is added to its timeout.
    static <A> A await(Future<A> future, Duration callTimeout, AtomicLong waited)
            throws InterruptedException, ExecutionException, TimeoutException {
        long deadline = System.nanoTime() + callTimeout.toNanos();
        long counted = 0;
        while (true) {
            try {
                return future.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            } catch (TimeoutException timedOut) {
                long now = waited.get();
                if (now > counted) {
                    deadline += now - counted;
                    counted = now;
                    continue;
                }
                future.cancel(true);
                throw timedOut;
            }
        }
    }

    private <A> PluginOutcome<A> unavailable(String instance, String kind, String operation) {
        LOGGER.warn("Plugin unavailable instance={} kind={} operation={}", instance, kind, operation);
        return new PluginOutcome.Unavailable<>("Plugin unavailable.");
    }

    private record CallContext(String instanceId, Map<String, String> configuration,
            Map<String, String> secrets, PluginHttp http, Clock clock,
            LocalPasswords localPasswords, BooleanSupplier cancelled) implements PluginContext {
        @Override
        public System.Logger logger() {
            return System.getLogger("vera.plugin." + instanceId);
        }

        @Override
        public LocalPasswords localPasswords() {
            return localPasswords;
        }

        @Override
        public boolean isCancelled() {
            return cancelled.getAsBoolean() || Thread.currentThread().isInterrupted();
        }
    }
}
