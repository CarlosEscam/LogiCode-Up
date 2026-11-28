package co.edu.unipamplona.logicode.grading.infrastructure;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import co.edu.unipamplona.logicode.grading.domain.CourseAiSettings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface JpaCourseAiSettingsRepository extends JpaRepository<CourseAiSettings, UUID> {

    @Modifying
    @Query(value = "INSERT INTO course_ai_setting (course_id, auto_publish_threshold, updated_at, version)"
            + " VALUES (:courseId, :threshold, :now, 0) ON CONFLICT (course_id) DO NOTHING", nativeQuery = true)
    int insertIfMissing(UUID courseId, int threshold, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CourseAiSettings s where s.courseId = :courseId")
    Optional<CourseAiSettings> lockByCourse(UUID courseId);
}
