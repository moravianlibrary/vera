package cz.mzk.vera.jobs;

import static cz.mzk.vera.db.tables.Tables.JOBS;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import cz.mzk.vera.telemetry.Telemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import org.slf4j.MDC;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

// B5. A lease makes abandoned work claimable; plugin calls never hold a database transaction.
@Service
public class JobRunner {
    private static final int MAX_RUNS_AT_ONCE = 10_000;

    private final DSLContext dsl;
    private final Clock clock;
    private final JsonMapper json;
    private final Map<String, JobKind<?>> kinds;
    private final Jobs jobs;
    private final Duration leaseRenewal;
    private final String claimedBy = UUID.randomUUID().toString();

    public JobRunner(DSLContext dsl, Clock clock, JsonMapper json, Jobs jobs, List<JobKind<?>> kinds,
            @Value("${vera.jobs.lease-renewal:PT30S}") Duration leaseRenewal) {
        this.jobs = jobs;
        this.leaseRenewal = leaseRenewal;
        this.dsl = dsl;
        this.clock = clock;
        this.json = json;
        this.kinds = new HashMap<>();
        for (JobKind<?> kind : kinds) {
            this.kinds.put(kind.name(), kind);
        }
    }

    public RunReport runDue() {
        int ran = 0;
        int failed = 0;
        for (int count = 0; count < MAX_RUNS_AT_ONCE; count++) {
            Job job = claim();
            if (job == null) {
                return new RunReport(ran, failed);
            }
            JobKind<?> kind = kinds.get(job.kind());
            try {
                if (kind == null) {
                    throw new IllegalStateException("No handler for jobs of kind " + job.kind());
                }
                runOne(kind, job);
                ran++;
            } catch (Exception exception) {
                markFailed(kind, job, messageOf(exception));
                failed++;
            }
        }
        throw new IllegalStateException("More than " + MAX_RUNS_AT_ONCE + " jobs were due at once");
    }

    private <T> void runOne(JobKind<T> kind, Job job) throws Exception {
        Span span = Telemetry.startJob(job.kind(), job.traceParent());
        Scope scope = span.makeCurrent();
        String previousJobKind = MDC.get("vera.job.kind");
        MDC.put("vera.job.kind", job.kind());
        try {
            T found = callLeased(kind, job);
            dsl.transaction(configuration -> {
                kind.apply(DSL.using(configuration), job, found);
                DSL.using(configuration).update(JOBS)
                        .set(JOBS.STATE, "done")
                        .set(JOBS.RAN_AT, clock.instant().atOffset(ZoneOffset.UTC))
                        .set(JOBS.LEASE_UNTIL, (OffsetDateTime) null)
                        .set(JOBS.CLAIMED_BY, (String) null)
                        .set(JOBS.ERROR, (String) null)
                        .where(JOBS.ID.eq(job.id()))
                        .execute();
            });
            span.setAttribute("vera.job.outcome", "done");
            Telemetry.finish(span, null);
        } catch (Exception exception) {
            span.setAttribute("vera.job.outcome", "failed");
            Telemetry.finish(span, exception);
            throw exception;
        } catch (Error error) {
            span.setAttribute("vera.job.outcome", "failed");
            Telemetry.finish(span, error);
            throw error;
        } finally {
            scope.close();
            if (previousJobKind == null) {
                MDC.remove("vera.job.kind");
            } else {
                MDC.put("vera.job.kind", previousJobKind);
            }
        }
    }

    private Job claim() {
        Instant now = clock.instant();
        return dsl.transactionResult(configuration -> {
            DSLContext tx = DSL.using(configuration);
            var row = tx.selectFrom(JOBS)
                    .where(JOBS.DUE_AT.le(now.atOffset(ZoneOffset.UTC)))
                    .and(JOBS.STATE.eq("due").or(JOBS.STATE.eq("running")
                            .and(JOBS.LEASE_UNTIL.le(now.atOffset(ZoneOffset.UTC)))))
                    .orderBy(JOBS.DUE_AT, JOBS.ID)
                    .limit(1)
                    .forUpdate()
                    .skipLocked()
                    .fetchOne();
            if (row == null) {
                return null;
            }
            tx.update(JOBS)
                    .set(JOBS.STATE, "running")
                    .set(JOBS.ATTEMPT, row.getAttempt() + 1)
                    .set(JOBS.LEASE_UNTIL, now.plus(Jobs.LEASE).atOffset(ZoneOffset.UTC))
                    .set(JOBS.CLAIMED_BY, claimedBy)
                    .where(JOBS.ID.eq(row.getId()))
                    .execute();
            return new Job(row.getId(), row.getKind(), row.getDueAt().toInstant(),
                    json.readTree(row.getPayload().data()), row.getAttempt() + 1, row.getTraceParent());
        });
    }

    // A call can outlast the lease (a recheck of 200 documents takes minutes). The lease is renewed
    // while it runs, so another worker does not claim the same job and repeat its work.
    private <T> T callLeased(JobKind<T> kind, Job job) throws Exception {
        var heartbeat = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());
        heartbeat.scheduleAtFixedRate(() -> {
            try {
                jobs.extendLease(dsl, job, clock.instant());
            } catch (RuntimeException ignored) {
                // A database hiccup; the lease still has minutes left and the next tick tries again.
            }
        }, leaseRenewal.toMillis(), leaseRenewal.toMillis(), TimeUnit.MILLISECONDS);
        try {
            return kind.call(job);
        } finally {
            heartbeat.shutdownNow();
        }
    }

    private void markFailed(JobKind<?> kind, Job job, String error) {
        dsl.transaction(configuration -> {
            markFailed(DSL.using(configuration), job.id(), error);
            if (kind != null) kind.failed(DSL.using(configuration), job, error);
        });
    }

    private void markFailed(DSLContext dsl, long id, String error) {
        dsl.update(JOBS)
                .set(JOBS.STATE, "failed")
                .set(JOBS.RAN_AT, clock.instant().atOffset(ZoneOffset.UTC))
                .set(JOBS.LEASE_UNTIL, (OffsetDateTime) null)
                .set(JOBS.CLAIMED_BY, (String) null)
                .set(JOBS.ERROR, error)
                .where(JOBS.ID.eq(id))
                .execute();
    }

    private String messageOf(Exception exception) {
        return exception.getMessage() == null ? exception.toString() : exception.getMessage();
    }

    public record RunReport(int ran, int failed) { }
}
