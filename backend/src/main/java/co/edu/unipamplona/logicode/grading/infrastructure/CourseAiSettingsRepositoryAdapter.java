package co.edu.unipamplona.logicode.grading.infrastructure;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.application.CourseAiSettingsRepository;
import co.edu.unipamplona.logicode.grading.domain.CourseAiSettings;
import co.edu.unipamplona.logicode.grading.domain.PublicationThreshold;
import org.springframework.stereotype.Repository;

@Repository
class CourseAiSettingsRepositoryAdapter implements CourseAiSettingsRepository {

    private final JpaCourseAiSettingsRepository jpa;

    CourseAiSettingsRepositoryAdapter(JpaCourseAiSettingsRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<CourseAiSettings> findByCourse(UUID courseId) {
        return jpa.findById(courseId);
    }

    @Override
    public CourseAiSettings lockForChange(UUID courseId, Instant now) {
        jpa.insertIfMissing(courseId, PublicationThreshold.DEFAULT.percent(), now);
        return jpa.lockByCourse(courseId).orElseThrow();
    }

    @Override
    public CourseAiSettings save(CourseAiSettings settings) {
        return jpa.save(settings);
    }
}
