package com.careerflow.domain.entities;

import com.careerflow.domain.entities.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "star_evaluations")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StarEvaluation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submission_id", nullable = false, unique = true)
    private Submission submission;

    @Column(name = "situation_score")
    private Double situationScore;

    @Column(name = "task_score")
    private Double taskScore;

    @Column(name = "action_score")
    private Double actionScore;

    @Column(name = "result_score")
    private Double resultScore;

    @Column(name = "final_score")
    private Double finalScore;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_status", nullable = false, length = 20)
    @Builder.Default
    private EvaluationStatus evaluationStatus = EvaluationStatus.PENDING;

    @Column(nullable = false)
    @Builder.Default
    private int attempts = 0;

    /** A slow AI call that graded an older revision must not overwrite a newer edit (optimistic lock). */
    @Version
    private Long version;

    @Column(name = "evaluated_at")
    @CreationTimestamp
    private LocalDateTime evaluatedAt;

    public static Double calculateFinalScore(Double situationScore, Double taskScore,
                                             Double actionScore, Double resultScore) {
        return (situationScore * 0.2) + (taskScore * 0.2) + (actionScore * 0.3) + (resultScore * 0.3);
    }
}
