package co.edu.unipamplona.logicode.grading.experimento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.AiGradingPolicy;
import co.edu.unipamplona.logicode.grading.domain.Grade;
import co.edu.unipamplona.logicode.grading.domain.GradeSource;
import co.edu.unipamplona.logicode.grading.domain.PublicationPolicy;
import co.edu.unipamplona.logicode.grading.domain.PublicationThreshold;
import co.edu.unipamplona.logicode.grading.domain.ReviewReason;

/**
 * El mismo flujo con el Domain Model que ya usa LogiCode: la decisión la toma AiGradingPolicy, la variante la elige
 * PublicationPolicy y el cambio de estado lo hace Grade. Los dos procedimientos solo coordinan.
 */
final class PublicacionDomainModel {

    private PublicacionDomainModel() {
    }

    static Grade aplicar(AiGradingPolicy.Decision decision, boolean calibrando, PublicationThreshold umbral,
            Instant ahora) {
        Grade grade = Grade.forAi(UUID.randomUUID(), UUID.randomUUID(), ahora);
        PublicationPolicy policy = calibrando ? PublicationPolicy.CALIBRATION : politica(umbral);
        PublicationPolicy.Verdict verdict = policy.decide(decision);
        if (verdict.publish()) {
            grade.publish(decision.score(), null, GradeSource.AI, null, ahora);
        } else {
            grade.sendToReview(verdict.reason(), ahora);
        }
        return grade;
    }

    static boolean simular(AiGradingPolicy.Decision decision, PublicationThreshold umbral) {
        return politica(umbral).decide(decision).publish();
    }

    /** Regla nueva del experimento: una nota menor que 3,0 la confirma el docente. */
    private static PublicationPolicy politica(PublicationThreshold umbral) {
        PublicationPolicy base = PublicationPolicy.automatic(umbral);
        return decision -> decision.publishes() && decision.score().compareTo(new BigDecimal("3.0")) < 0
                ? new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE) : base.decide(decision);
    }
}
