package co.edu.unipamplona.logicode.grading.application;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.CourseAiSettings;
import co.edu.unipamplona.logicode.grading.domain.PublicationThreshold;
import co.edu.unipamplona.logicode.identity.application.Actor;
import co.edu.unipamplona.logicode.shared.application.ApplicationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CR-01: el docente del curso puede exigir más confianza para que la IA publique sola (de 80 % a 100 %). La consulta
 * quien ve el trabajo del curso; la cambia solo quien califica en él.
 */
@Service
public class ConfigureAiPublication {

    /** Lo que muestra la pantalla Control del curso. */
    public record View(int threshold, int minimum, int maximum, Instant updatedAt, boolean canChange) {
    }

    private final CourseAiSettingsRepository settings;
    private final GradingAccess access;
    private final Clock clock;

    public ConfigureAiPublication(CourseAiSettingsRepository settings, GradingAccess access, Clock clock) {
        this.settings = settings;
        this.access = access;
        this.clock = clock;
    }

    /** Para el procesamiento de la cola: sin registro, el 80 % aprobado. */
    @Transactional(readOnly = true)
    public PublicationThreshold thresholdFor(UUID courseId) {
        return settings.findByCourse(courseId).map(CourseAiSettings::threshold).orElse(PublicationThreshold.DEFAULT);
    }

    @Transactional(readOnly = true)
    public View status(Actor actor, UUID courseId) {
        access.requireViewCourseWork(actor, courseId);
        return view(actor, courseId, settings.findByCourse(courseId).orElse(null));
    }

    @Transactional
    public View change(Actor actor, UUID courseId, int percent) {
        access.requireViewCourseWork(actor, courseId);
        if (!access.canGrade(actor, courseId)) {
            throw ApplicationException.forbidden("Solo el docente del curso puede cambiar cuándo publica sola la IA.");
        }
        PublicationThreshold threshold;
        try {
            threshold = new PublicationThreshold(percent);
        } catch (IllegalArgumentException e) {
            throw ApplicationException.businessRule(e.getMessage());
        }
        Instant now = clock.instant();
        CourseAiSettings current = settings.lockForChange(courseId, now);
        if (current.changeThreshold(threshold, actor.userId(), now)) {
            current = settings.save(current);
        }
        return view(actor, courseId, current);
    }

    private View view(Actor actor, UUID courseId, CourseAiSettings current) {
        PublicationThreshold threshold = current == null ? PublicationThreshold.DEFAULT : current.threshold();
        return new View(threshold.percent(), PublicationThreshold.MINIMUM, PublicationThreshold.MAXIMUM,
                current == null ? null : current.getUpdatedAt(), access.canGrade(actor, courseId));
    }
}
