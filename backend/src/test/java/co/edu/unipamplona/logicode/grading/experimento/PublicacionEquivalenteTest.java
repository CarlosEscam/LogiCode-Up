package co.edu.unipamplona.logicode.grading.experimento;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.AiGradingPolicy;
import co.edu.unipamplona.logicode.grading.domain.Grade;
import co.edu.unipamplona.logicode.grading.domain.PublicationThreshold;
import co.edu.unipamplona.logicode.grading.domain.RubricCriterion;
import co.edu.unipamplona.logicode.grading.domain.RubricVersion;
import org.junit.jupiter.api.Test;

/** Los mismos casos, con la misma entrada y el mismo resultado esperado, para las dos versiones (guía 12). */
class PublicacionEquivalenteTest {

    private static final Instant AHORA = Instant.parse("2026-11-27T20:00:00Z");
    private static final RubricVersion RUBRICA = new RubricVersion(UUID.randomUUID(), 1, "Enunciado", "Esperada",
            List.of(new RubricCriterion("Lectura", null, new BigDecimal("6")),
                    new RubricCriterion("Cálculo", null, new BigDecimal("4"))),
            List.of(), null, UUID.randomUUID(), AHORA);

    private static AiGradingPolicy.Decision decision(int confianza, String lectura, String calculo) {
        return AiGradingPolicy.decide(RUBRICA, true, confianza,
                List.of(new AiGradingPolicy.CriterionResult(new BigDecimal(lectura), null),
                        new AiGradingPolicy.CriterionResult(new BigDecimal(calculo), null)));
    }

    private static void mismoResultado(int confianza, String lectura, String calculo, boolean calibrando, int umbral,
            String estado, String motivo, String nota) {
        BigDecimal puntos = new BigDecimal(lectura).add(new BigDecimal(calculo));
        PublicacionTransactionScript.FilaNota fila = PublicacionTransactionScript.aplicar(true, confianza, puntos,
                BigDecimal.TEN, calibrando, umbral);
        Grade grade = PublicacionDomainModel.aplicar(decision(confianza, lectura, calculo), calibrando,
                new PublicationThreshold(umbral), AHORA);

        assertThat(fila.status()).isEqualTo(estado);
        assertThat(grade.getStatus().name()).isEqualTo(estado);
        assertThat(fila.reviewReason()).isEqualTo(motivo);
        assertThat(grade.getReviewReason() == null ? null : grade.getReviewReason().name()).isEqualTo(motivo);
        if (nota == null) {
            assertThat(fila.score()).isNull();
            assertThat(grade.getScore()).isNull();
        } else {
            assertThat(fila.score()).isEqualByComparingTo(nota);
            assertThat(grade.getScore()).isEqualByComparingTo(nota);
        }
    }

    @Test
    void caso1ConfianzaSuficienteSePublica() {
        mismoResultado(92, "6", "3", false, 80, "PUBLISHED", null, "4.5");
    }

    @Test
    void caso2NoAlcanzaElUmbralDelCurso() {
        mismoResultado(85, "6", "3", false, 90, "PENDING_REVIEW", "LOW_CONFIDENCE", null);
    }

    @Test
    void caso3CursoEnCalibracion() {
        mismoResultado(92, "6", "3", true, 80, "PENDING_REVIEW", "CALIBRATION", null);
    }

    @Test
    void laSimulacionDeControlCoincide() {
        assertThat(PublicacionTransactionScript.simular(true, 85, new BigDecimal("9"), BigDecimal.TEN, 90)).isFalse();
        assertThat(PublicacionDomainModel.simular(decision(85, "6", "3"), new PublicationThreshold(90))).isFalse();
        assertThat(PublicacionTransactionScript.simular(true, 95, new BigDecimal("9"), BigDecimal.TEN, 90)).isTrue();
        assertThat(PublicacionDomainModel.simular(decision(95, "6", "3"), new PublicationThreshold(90))).isTrue();
    }

    @Test
    void reglaNuevaUnaNotaReprobatoriaLaConfirmaElDocente() {
        mismoResultado(95, "3", "2", false, 80, "PENDING_REVIEW", "LOW_CONFIDENCE", null);
        assertThat(PublicacionTransactionScript.simular(true, 95, new BigDecimal("5"), BigDecimal.TEN, 80)).isFalse();
        assertThat(PublicacionDomainModel.simular(decision(95, "3", "2"), PublicationThreshold.DEFAULT)).isFalse();
    }
}
