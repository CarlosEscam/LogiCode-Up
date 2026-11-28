package co.edu.unipamplona.logicode.grading.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

/** Guía 13: la regla "se publicaría sola" como especificación, con umbral 90 y con el 80 por defecto. */
class PublishableAloneTest {

    static final PublicationThreshold NINETY = new PublicationThreshold(90);

    @ParameterizedTest(name = "legible={0}, confianza={1}, nota={2} -> {3}")
    @CsvSource({
            "true, 90, 4.0, true",
            "true, 89, 4.0, false",
            "true, 100, 0.0, true",
            "false, 99, 4.0, false",
            "true, 95, , false",
            "true, , 4.0, false"
    })
    void truthTableWithThresholdNinety(boolean legible, Integer confidence, BigDecimal score, boolean expected) {
        PublishableAlone.Proposal proposal = new PublishableAlone.Proposal(legible, confidence, score);
        assertThat(PublishableAlone.under(NINETY).isSatisfiedBy(proposal)).isEqualTo(expected);
    }

    @Test
    void combinationsAgreeWithTheirParts() {
        PublishableAlone.Proposal confidentButIllegible = new PublishableAlone.Proposal(false, 95, null);
        assertThat(PublishableAlone.confidentEnough(NINETY).isSatisfiedBy(confidentButIllegible)).isTrue();
        assertThat(PublishableAlone.LEGIBLE_WITH_SCORE.not().isSatisfiedBy(confidentButIllegible)).isTrue();
        assertThat(PublishableAlone.under(NINETY).isSatisfiedBy(confidentButIllegible)).isFalse();
    }

    @Test
    void aDecisionTheDefaultRulePublishesWaitsUnderNinety() {
        AiGradingPolicy.Decision decision = AiGradingPolicy.decide(AiGradingPolicyTest.RUBRIC, true, 85,
                java.util.List.of(new AiGradingPolicy.CriterionResult(new BigDecimal("6"), "ok"),
                        new AiGradingPolicy.CriterionResult(new BigDecimal("2"), "ok")));
        PublishableAlone.Proposal proposal = PublishableAlone.Proposal.of(decision);
        assertThat(PublishableAlone.under(PublicationThreshold.DEFAULT).isSatisfiedBy(proposal)).isTrue();
        assertThat(PublishableAlone.under(NINETY).isSatisfiedBy(proposal)).isFalse();
    }
}
