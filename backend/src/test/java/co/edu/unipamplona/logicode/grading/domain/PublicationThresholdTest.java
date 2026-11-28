package co.edu.unipamplona.logicode.grading.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** CR-01: el umbral por curso es un objeto de valor entre 80 y 100; los ajustes del curso conservan su identidad. */
class PublicationThresholdTest {

    private static final Instant T0 = Instant.parse("2026-11-27T15:00:00Z");

    @Test
    void acceptsFromEightyToOneHundredAndComparesByValue() {
        assertThat(new PublicationThreshold(80)).isEqualTo(PublicationThreshold.DEFAULT);
        assertThat(new PublicationThreshold(100).percent()).isEqualTo(100);
        assertThat(new PublicationThreshold(90)).isEqualTo(new PublicationThreshold(90)).isNotEqualTo(PublicationThreshold.DEFAULT);
    }

    @Test
    void neverBelowTheApprovedEightyPercentNorAboveOneHundred() {
        assertThatThrownBy(() -> new PublicationThreshold(79)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("entre 80 % y 100 %");
        assertThatThrownBy(() -> new PublicationThreshold(101)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theLimitCountsAsReached() {
        assertThat(new PublicationThreshold(90).isReachedBy(90)).isTrue();
        assertThat(new PublicationThreshold(90).isReachedBy(89)).isFalse();
    }

    @Test
    void changingTheThresholdKeepsTheCourseAndRepeatingItChangesNothing() {
        UUID course = UUID.randomUUID();
        UUID teacher = UUID.randomUUID();
        CourseAiSettings settings = CourseAiSettings.defaultsFor(course, T0);
        assertThat(settings.threshold()).isEqualTo(PublicationThreshold.DEFAULT);

        assertThat(settings.changeThreshold(new PublicationThreshold(90), teacher, T0.plusSeconds(60))).isTrue();
        assertThat(settings.getCourseId()).isEqualTo(course);
        assertThat(settings.threshold().percent()).isEqualTo(90);
        assertThat(settings.getUpdatedBy()).isEqualTo(teacher);

        assertThat(settings.changeThreshold(new PublicationThreshold(90), UUID.randomUUID(), T0.plusSeconds(120)))
                .isFalse();
        assertThat(settings.getUpdatedAt()).isEqualTo(T0.plusSeconds(60));
        assertThat(settings.getUpdatedBy()).isEqualTo(teacher);
    }
}
