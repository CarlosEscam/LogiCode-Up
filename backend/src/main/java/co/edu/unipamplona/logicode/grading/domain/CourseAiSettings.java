package co.edu.unipamplona.logicode.grading.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Ajustes de la IA de un curso (CR-01). La identidad es el curso: el registro sigue siendo el mismo aunque cambie el
 * umbral. Sin registro, el curso usa el 80 % aprobado.
 */
@Entity
@Table(name = "course_ai_setting")
public class CourseAiSettings {

    @Id
    @Column(name = "course_id")
    private UUID courseId;

    @Column(name = "auto_publish_threshold", nullable = false)
    private int autoPublishThreshold;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected CourseAiSettings() {
    }

    public static CourseAiSettings defaultsFor(UUID courseId, Instant now) {
        CourseAiSettings settings = new CourseAiSettings();
        settings.courseId = courseId;
        settings.autoPublishThreshold = PublicationThreshold.DEFAULT.percent();
        settings.updatedAt = now;
        return settings;
    }

    public PublicationThreshold threshold() {
        return new PublicationThreshold(autoPublishThreshold);
    }

    /** Devuelve {@code false} si el umbral ya era ese: repetir la misma petición no cambia nada (ni la fecha). */
    public boolean changeThreshold(PublicationThreshold threshold, UUID by, Instant now) {
        if (threshold.percent() == autoPublishThreshold) {
            return false;
        }
        this.autoPublishThreshold = threshold.percent();
        this.updatedBy = by;
        this.updatedAt = now;
        return true;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
