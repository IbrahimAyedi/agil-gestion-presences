-- V1 : schéma initial du gestionnaire de présences.
-- Référence fonctionnelle : frontend/src/lib/types.ts et frontend/src/mocks/ (handlers.ts, domain.ts).
-- Les identifiants sont des UUID générés par l'application.

-- Comptes applicatifs (ADMIN, ENSEIGNANT, RESPONSABLE). Les étudiants n'ont pas de compte (Q-10).
CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'ENSEIGNANT', 'RESPONSABLE'))
);
-- Unicité de l'adresse sans tenir compte de la casse (mock : duplicateEmail).
CREATE UNIQUE INDEX uk_users_email ON users (lower(email));

-- Classes. Pas de suppression : archivage (EF-01, Q-12).
CREATE TABLE classes (
    id         UUID         PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    level      VARCHAR(100) NOT NULL,
    program    VARCHAR(100) NOT NULL,
    archived   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Affectation des enseignants (ClassGroup.teacherIds). Le frontend en limite le nombre à 1.
CREATE TABLE class_teachers (
    class_id   UUID NOT NULL REFERENCES classes (id) ON DELETE CASCADE,
    teacher_id UUID NOT NULL REFERENCES users (id),
    PRIMARY KEY (class_id, teacher_id)
);
CREATE INDEX ix_class_teachers_teacher ON class_teachers (teacher_id);

-- Étudiants. Pas de suppression : désactivation (EF-02).
CREATE TABLE students (
    id           UUID         PRIMARY KEY,
    registration VARCHAR(30)  NOT NULL,
    first_name   VARCHAR(100) NOT NULL,
    last_name    VARCHAR(100) NOT NULL,
    email        VARCHAR(160),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- Numéro d'inscription unique sans tenir compte de la casse (RM-01, mock : duplicateStudent).
CREATE UNIQUE INDEX uk_students_registration ON students (upper(registration));

-- Inscriptions datées, historique conservé (EF-03). Le non-chevauchement est contrôlé par le service.
CREATE TABLE enrollments (
    id          UUID        PRIMARY KEY,
    class_id    UUID        NOT NULL REFERENCES classes (id),
    student_id  UUID        NOT NULL REFERENCES students (id),
    enrolled_on DATE        NOT NULL,
    ended_on    DATE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_enrollments_period CHECK (ended_on IS NULL OR ended_on >= enrolled_on)
);
CREATE INDEX ix_enrollments_class_student ON enrollments (class_id, student_id);
CREATE INDEX ix_enrollments_student ON enrollments (student_id);

-- Séances de cours. Nommée class_sessions pour éviter la confusion avec la session HTTP.
-- revision : compteur de verrouillage optimiste exposé par la feuille (AttendanceSheet.revision).
CREATE TABLE class_sessions (
    id           UUID         PRIMARY KEY,
    class_id     UUID         NOT NULL REFERENCES classes (id),
    teacher_id   UUID         NOT NULL REFERENCES users (id),
    session_date DATE         NOT NULL,
    starts_at    TIME         NOT NULL,
    ends_at      TIME         NOT NULL,
    subject      VARCHAR(100) NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'PLANIFIEE',
    revision     INTEGER      NOT NULL DEFAULT 0,
    opened_at    TIMESTAMPTZ,
    closed_at    TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_class_sessions_status CHECK (status IN ('PLANIFIEE', 'OUVERTE', 'CLOTUREE')),
    CONSTRAINT ck_class_sessions_hours CHECK (ends_at > starts_at),
    CONSTRAINT ck_class_sessions_revision CHECK (revision >= 0)
);
CREATE INDEX ix_class_sessions_class_date ON class_sessions (class_id, session_date DESC, starts_at DESC);
CREATE INDEX ix_class_sessions_teacher ON class_sessions (teacher_id);

-- Liste des étudiants admissibles figée à l'ouverture de la séance (mock : SessionRecord.roster).
CREATE TABLE session_roster (
    session_id UUID NOT NULL REFERENCES class_sessions (id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES students (id),
    PRIMARY KEY (session_id, student_id)
);
CREATE INDEX ix_session_roster_student ON session_roster (student_id);

-- Présences. Une seule ligne par couple séance–étudiant (RM-04).
-- La clé étrangère composite garantit que seul un étudiant de la liste figée peut être noté.
-- justified : conservé pour le contrat frontend ; aucune saisie dans le MVP (Q-02 hors périmètre).
CREATE TABLE attendance_records (
    id          UUID        PRIMARY KEY,
    session_id  UUID        NOT NULL,
    student_id  UUID        NOT NULL,
    status      VARCHAR(10) NOT NULL,
    justified   BOOLEAN     NOT NULL DEFAULT FALSE,
    recorded_at TIMESTAMPTZ NOT NULL,
    recorded_by UUID        REFERENCES users (id),
    CONSTRAINT ck_attendance_status CHECK (status IN ('PRESENT', 'ABSENT', 'RETARD')),
    CONSTRAINT uk_attendance_session_student UNIQUE (session_id, student_id),
    CONSTRAINT fk_attendance_roster FOREIGN KEY (session_id, student_id)
        REFERENCES session_roster (session_id, student_id) ON DELETE CASCADE
);
CREATE INDEX ix_attendance_student ON attendance_records (student_id);
