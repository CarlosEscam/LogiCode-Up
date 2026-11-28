package co.edu.unipamplona.logicode.grading.experimento;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Experimento de la guía 12 de Software III: el mismo flujo de publicación escrito como Transaction Script. Cada
 * operación es un procedimiento que recibe datos sueltos y decide con condicionales; las reglas viven dentro de cada
 * procedimiento. No se usa en producción.
 */
final class PublicacionTransactionScript {

    /** Fila de la nota tal como quedaría en la tabla grade. */
    record FilaNota(String status, String reviewReason, BigDecimal score) {
    }

    private PublicacionTransactionScript() {
    }

    /** Aplica el resultado de la IA a la nota de una entrega. */
    static FilaNota aplicar(boolean legible, int confianza, BigDecimal puntos, BigDecimal total, boolean calibrando,
            int umbralCurso) {
        if (!legible) {
            return new FilaNota("PENDING_REVIEW", "ILLEGIBLE", null);
        }
        if (confianza < 80) {
            return new FilaNota("PENDING_REVIEW", "LOW_CONFIDENCE", null);
        }
        if (calibrando) {
            return new FilaNota("PENDING_REVIEW", "CALIBRATION", null);
        }
        if (confianza < umbralCurso) {
            return new FilaNota("PENDING_REVIEW", "LOW_CONFIDENCE", null);
        }
        BigDecimal nota = puntos.multiply(new BigDecimal("5")).divide(total, 1, RoundingMode.HALF_UP);
        if (nota.compareTo(new BigDecimal("3.0")) < 0) {
            return new FilaNota("PENDING_REVIEW", "LOW_CONFIDENCE", null);
        }
        return new FilaNota("PUBLISHED", null, nota);
    }

    /** Para la pantalla Control: ¿se habría publicado sola con este umbral? */
    static boolean simular(boolean legible, int confianza, BigDecimal puntos, BigDecimal total, int umbral) {
        if (!legible || confianza < 80) {
            return false;
        }
        BigDecimal nota = puntos.multiply(new BigDecimal("5")).divide(total, 1, RoundingMode.HALF_UP);
        if (nota.compareTo(new BigDecimal("3.0")) < 0) {
            return false;
        }
        return confianza >= umbral;
    }
}
