package co.edu.unipamplona.logicode.grading.application;

import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.AiCalibration;
import co.edu.unipamplona.logicode.grading.domain.CourseAiSettings;
import co.edu.unipamplona.logicode.grading.domain.PublicationPolicy;
import co.edu.unipamplona.logicode.grading.domain.PublicationThreshold;
import org.springframework.stereotype.Component;

/**
 * Elige la política de publicación de un curso (guía 9 de Software III). Antes RunAiGrading dependía de dos casos de
 * uso completos (CalibrateAi y ConfigureAiPublication) solo para esto; ahora depende de esta pieza, que lee los dos
 * registros del curso.
 */
@Component
public class CoursePublicationPolicies {

    private final AiCalibrationRepository calibrations;
    private final CourseAiSettingsRepository settings;

    public CoursePublicationPolicies(AiCalibrationRepository calibrations, CourseAiSettingsRepository settings) {
        this.calibrations = calibrations;
        this.settings = settings;
    }

    /**
     * Un curso sin registro de calibración no está en calibración (T-109). En calibración el docente confirma todo
     * (T-90); si no, la IA publica con el umbral del curso (80 % por defecto, CR-01).
     */
    public PublicationPolicy policyFor(UUID courseId) {
        if (calibrations.findByCourse(courseId).map(AiCalibration::isOpen).orElse(false)) {
            return PublicationPolicy.CALIBRATION;
        }
        return PublicationPolicy.automatic(settings.findByCourse(courseId).map(CourseAiSettings::threshold)
                .orElse(PublicationThreshold.DEFAULT));
    }
}
