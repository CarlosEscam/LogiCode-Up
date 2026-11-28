package co.edu.unipamplona.logicode.grading.domain;

/**
 * Qué se hace con la evaluación de la IA en un curso (Strategy, guía 3 de Software III). Hoy hay dos
 * variantes: la publicación automática con la regla del 80 % (RN-09, RN-11) y la calibración (T-90), donde lo que se
 * habría publicado lo confirma el docente. El servicio que procesa la cola solo conoce este contrato.
 */
public interface PublicationPolicy {

    /** Publicar la nota propuesta o mandarla a Por revisar con su motivo. */
    record Verdict(boolean publish, ReviewReason reason) {

        static Verdict publishScore() {
            return new Verdict(true, null);
        }

        static Verdict review(ReviewReason reason) {
            return new Verdict(false, reason);
        }
    }

    Verdict decide(AiGradingPolicy.Decision decision);

    /**
     * Publicación automática: contenido legible y confianza que alcanza el umbral del curso (80 % si el docente no
     * pidió más, CR-01). Una decisión que no cumpliría ni el 80 % conserva su motivo.
     */
    static PublicationPolicy automatic(PublicationThreshold threshold) {
        Specification<PublishableAlone.Proposal> rule = PublishableAlone.under(threshold);
        return decision -> {
            if (rule.isSatisfiedBy(PublishableAlone.Proposal.of(decision))) {
                return Verdict.publishScore();
            }
            return decision.publishes() ? Verdict.review(ReviewReason.LOW_CONFIDENCE)
                    : Verdict.review(decision.reviewReason());
        };
    }

    /** Regla aprobada: contenido legible y confianza de 80 % o más se publica sola. */
    PublicationPolicy AUTOMATIC = automatic(PublicationThreshold.DEFAULT);

    /** Curso en calibración: nada se publica solo; lo que cumpliría la regla llega al docente como CALIBRATION. */
    PublicationPolicy CALIBRATION = decision -> decision.publishes() ? Verdict.review(ReviewReason.CALIBRATION)
            : Verdict.review(decision.reviewReason());
}
