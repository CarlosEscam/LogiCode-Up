package co.edu.unipamplona.logicode.grading.domain;

import static co.edu.unipamplona.logicode.grading.domain.AiGradingPolicyTest.RUBRIC;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Contrato que toda variante de PublicationPolicy debe cumplir (guía 9 de Software III, sustitución de Liskov): la
 * misma prueba para cada una. Una variante que "publique" algo ilegible o por debajo del 80 % rompe RN-09 y falla aquí.
 */
class PublicationPolicyContractTest {

    static Stream<PublicationPolicy> variants() {
        return Stream.of(PublicationPolicy.AUTOMATIC, PublicationPolicy.automatic(new PublicationThreshold(90)),
                PublicationPolicy.automatic(new PublicationThreshold(100)), PublicationPolicy.CALIBRATION);
    }

    private static AiGradingPolicy.Decision decision(boolean legible, int confidence) {
        return AiGradingPolicy.decide(RUBRIC, legible, confidence, legible
                ? List.of(new AiGradingPolicy.CriterionResult(new BigDecimal("6"), null),
                        new AiGradingPolicy.CriterionResult(new BigDecimal("4"), null))
                : List.of());
    }

    @ParameterizedTest
    @MethodSource("variants")
    void neverPublishesIllegibleContentAndKeepsTheReason(PublicationPolicy policy) {
        assertThat(policy.decide(decision(false, 100)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.ILLEGIBLE));
    }

    @ParameterizedTest
    @MethodSource("variants")
    void neverPublishesBelowTheApprovedEightyPercent(PublicationPolicy policy) {
        assertThat(policy.decide(decision(true, 79)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE));
    }

    @ParameterizedTest
    @MethodSource("variants")
    void eitherPublishesOrGivesTheTeacherAReason(PublicationPolicy policy) {
        for (int confidence = 0; confidence <= 100; confidence++) {
            PublicationPolicy.Verdict verdict = policy.decide(decision(true, confidence));
            assertThat(verdict.publish() ? verdict.reason() == null : verdict.reason() != null)
                    .as("confianza %d", confidence).isTrue();
            if (verdict.publish()) {
                assertThat(confidence).isGreaterThanOrEqualTo(PublicationThreshold.MINIMUM);
            }
        }
    }
}
