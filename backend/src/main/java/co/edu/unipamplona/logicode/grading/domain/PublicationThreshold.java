package co.edu.unipamplona.logicode.grading.domain;

/**
 * Confianza mínima con la que la IA publica sola en un curso (CR-01). Objeto de valor: se compara por su número y no
 * cambia. El piso es el 80 % aprobado en RN-09 y RN-11; un docente puede pedir más, nunca menos.
 */
public record PublicationThreshold(int percent) {

    public static final int MINIMUM = 80;
    public static final int MAXIMUM = 100;
    public static final PublicationThreshold DEFAULT = new PublicationThreshold(MINIMUM);

    public PublicationThreshold {
        if (percent < MINIMUM || percent > MAXIMUM) {
            throw new IllegalArgumentException("La confianza mínima para publicar debe estar entre " + MINIMUM
                    + " % y " + MAXIMUM + " %; se recibió " + percent + " %.");
        }
    }

    /** La confianza reportada alcanza el umbral (el límite cuenta: 80 con umbral 80 publica). */
    public boolean isReachedBy(int confidence) {
        return confidence >= percent;
    }
}
