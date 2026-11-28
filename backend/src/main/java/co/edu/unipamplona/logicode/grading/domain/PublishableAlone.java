package co.edu.unipamplona.logicode.grading.domain;

import java.math.BigDecimal;

/**
 * Cuándo una propuesta de la IA se publicaría sola (RN-09, RN-11, CR-01): contenido legible con nota y confianza que
 * alcanza el umbral del curso. La usan la publicación automática y la concordancia de la calibración, así las dos
 * miden lo mismo.
 */
public final class PublishableAlone {

    /** Lo que se mira de una propuesta, venga de una decisión recién tomada o de una evaluación guardada. */
    public record Proposal(boolean legible, Integer confidence, BigDecimal score) {

        public static Proposal of(AiGradingPolicy.Decision decision) {
            return new Proposal(decision.outcome() != AiOutcome.ILLEGIBLE, decision.confidence(), decision.score());
        }

        public static Proposal of(AiEvaluation evaluation) {
            boolean legible = evaluation.getOutcome() != AiOutcome.FAILED
                    && evaluation.getOutcome() != AiOutcome.ILLEGIBLE && Boolean.TRUE.equals(evaluation.getLegible());
            return new Proposal(legible, evaluation.getConfidence(), evaluation.getProposedScore());
        }
    }

    public static final Specification<Proposal> LEGIBLE_WITH_SCORE = p -> p.legible() && p.score() != null;

    private PublishableAlone() {
    }

    public static Specification<Proposal> confidentEnough(PublicationThreshold threshold) {
        return p -> p.confidence() != null && threshold.isReachedBy(p.confidence());
    }

    public static Specification<Proposal> under(PublicationThreshold threshold) {
        return LEGIBLE_WITH_SCORE.and(confidentEnough(threshold));
    }
}
