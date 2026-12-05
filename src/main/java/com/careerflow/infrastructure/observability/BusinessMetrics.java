package com.careerflow.infrastructure.observability;

import com.careerflow.domain.entities.ApplicationStatus;
import com.careerflow.domain.entities.EvaluationStatus;
import com.careerflow.domain.repositories.StarEvaluationRepository;
import com.careerflow.domain.valueobjects.Role;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/** Business metrics exposed at /actuator/prometheus (prefix {@code careerflow_}). */
@Component
public class BusinessMetrics {

    private final MeterRegistry registry;

    public BusinessMetrics(MeterRegistry registry, StarEvaluationRepository evaluationRepository) {
        this.registry = registry;
        for (EvaluationStatus status : new EvaluationStatus[]{EvaluationStatus.PENDING, EvaluationStatus.FAILED}) {
            Gauge.builder("careerflow.star.evaluations.backlog", () -> evaluationRepository.countByEvaluationStatus(status))
                    .description("STAR evaluations waiting for (re)processing")
                    .tag("status", status.name())
                    .register(registry);
        }
    }

    /** Times an AI evaluation call, tagged with outcome=success|failure. */
    public <T> T timeAiEvaluation(Supplier<T> call) {
        Timer.Sample sample = Timer.start(registry);
        String outcome = "failure";
        try {
            T result = call.get();
            outcome = "success";
            return result;
        } finally {
            sample.stop(Timer.builder("careerflow.ai.evaluation")
                    .description("Latency of the AI evaluation gateway")
                    .tag("outcome", outcome)
                    .register(registry));
        }
    }

    public void evaluationFinished(EvaluationStatus status) {
        counter("careerflow.star.evaluations", "status", status.name()).increment();
    }

    public void applicationCreated() {
        registry.counter("careerflow.applications.created").increment();
    }

    public void applicationStatusChanged(ApplicationStatus to) {
        counter("careerflow.applications.status.changes", "to", to.name()).increment();
    }

    public void userRegistered(Role role) {
        counter("careerflow.users.registered", "role", role.name()).increment();
    }

    private Counter counter(String name, String tag, String value) {
        return Counter.builder(name).tag(tag, value).register(registry);
    }
}
