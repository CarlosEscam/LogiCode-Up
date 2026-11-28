package co.edu.unipamplona.logicode.grading.domain;

import static co.edu.unipamplona.logicode.grading.domain.AiGradingPolicyTest.RUBRIC;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Las dos variantes de PublicationPolicy con las mismas decisiones de la IA (guía 3 de Software III). */
class PublicationPolicyTest {

    private static AiGradingPolicy.Decision decision(boolean legible, int confidence) {
        return AiGradingPolicy.decide(RUBRIC, legible, confidence, legible
                ? List.of(new AiGradingPolicy.CriterionResult(new BigDecimal("6"), null),
                        new AiGradingPolicy.CriterionResult(new BigDecimal("3"), null))
                : List.of());
    }

    @Test
    void automaticPublishesWhatMeetsTheEightyPercentRule() {
        assertThat(PublicationPolicy.AUTOMATIC.decide(decision(true, 80)))
                .isEqualTo(new PublicationPolicy.Verdict(true, null));
        assertThat(PublicationPolicy.AUTOMATIC.decide(decision(true, 79)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE));
    }

    @Test
    void calibrationSendsWhatWouldBePublishedToTheTeacher() {
        assertThat(PublicationPolicy.CALIBRATION.decide(decision(true, 80)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.CALIBRATION));
        assertThat(PublicationPolicy.CALIBRATION.decide(decision(true, 79)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE));
    }

    @Test
    void noVariantPublishesIllegibleContent() {
        for (PublicationPolicy policy : List.of(PublicationPolicy.AUTOMATIC, PublicationPolicy.CALIBRATION)) {
            assertThat(policy.decide(decision(false, 99)))
                    .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.ILLEGIBLE));
        }
    }

    @Test
    void aCourseThatAsksForNinetyPercentSendsEightyFiveToTheTeacher() {
        PublicationPolicy ninety = PublicationPolicy.automatic(new PublicationThreshold(90));
        assertThat(ninety.decide(decision(true, 85)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE));
        assertThat(ninety.decide(decision(true, 90))).isEqualTo(new PublicationPolicy.Verdict(true, null));
        assertThat(ninety.decide(decision(true, 79)))
                .isEqualTo(new PublicationPolicy.Verdict(false, ReviewReason.LOW_CONFIDENCE));
    }
}
