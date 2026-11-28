package co.edu.unipamplona.logicode.grading.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.CourseAiSettings;

public interface CourseAiSettingsRepository {

    Optional<CourseAiSettings> findByCourse(UUID courseId);

    /** Crea el registro del curso con el 80 % si falta y lo bloquea hasta el fin de la transacción. */
    CourseAiSettings lockForChange(UUID courseId, Instant now);

    CourseAiSettings save(CourseAiSettings settings);
}
