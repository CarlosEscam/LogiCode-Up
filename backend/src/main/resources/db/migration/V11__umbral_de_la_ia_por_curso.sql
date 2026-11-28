-- LogiCode · V11 · Confianza mínima para que la IA publique sola, por curso (CR-01)
-- Sin fila, el curso usa el 80 % aprobado (RN-09, RN-11). El docente puede subirlo, nunca bajarlo: la base lo
-- refuerza con la restricción aunque alguien escriba la tabla a mano.

CREATE TABLE course_ai_setting (
    course_id               UUID PRIMARY KEY REFERENCES course (id) ON DELETE CASCADE,
    auto_publish_threshold  INTEGER     NOT NULL DEFAULT 80,
    updated_by              UUID REFERENCES user_account (id),
    updated_at              TIMESTAMPTZ NOT NULL,
    version                 BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT course_ai_setting_threshold_ck CHECK (auto_publish_threshold BETWEEN 80 AND 100)
);
