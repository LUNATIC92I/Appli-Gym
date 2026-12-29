-- HBH English Academy, schéma initial. Les textes des conversations et des rédactions ne sont pas conservés par le serveur.
CREATE SEQUENCE sync_seq;

CREATE TABLE cefr_levels (code varchar(2) PRIMARY KEY, rank smallint NOT NULL UNIQUE);
INSERT INTO cefr_levels VALUES ('A1',1),('A2',2),('B1',3),('B2',4),('C1',5),('C2',6);

CREATE TABLE users (
  id uuid PRIMARY KEY, email varchar(254) NOT NULL, password_hash varchar(100) NOT NULL,
  role varchar(10) NOT NULL DEFAULT 'learner' CHECK (role IN ('learner','support','editor','admin')),
  disabled boolean NOT NULL DEFAULT false, created_at timestamptz NOT NULL DEFAULT now(), last_seen_at timestamptz);
CREATE UNIQUE INDEX users_email ON users (lower(email));

CREATE TABLE subscriptions (
  user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE, plan varchar(10) NOT NULL DEFAULT 'free' CHECK (plan IN ('free','premium')),
  source varchar(20) NOT NULL DEFAULT 'default', expires_at timestamptz, updated_at timestamptz NOT NULL DEFAULT now());

CREATE TABLE refresh_tokens (
  hash char(64) PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, family uuid NOT NULL,
  expires_at timestamptz NOT NULL, used_at timestamptz);
CREATE INDEX refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family ON refresh_tokens (family);
CREATE TABLE password_resets (hash char(64) PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, expires_at timestamptz NOT NULL);
CREATE INDEX password_resets_user ON password_resets (user_id);

CREATE TABLE user_profiles (user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE, data jsonb NOT NULL, updated_ms bigint NOT NULL, seq bigint NOT NULL);
CREATE TABLE user_settings (user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE, email_opt_in boolean NOT NULL DEFAULT false);
CREATE TABLE learning_objectives (user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, objective varchar(120) NOT NULL, PRIMARY KEY (user_id, objective));
CREATE TABLE user_assessments (
  id bigserial PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, level varchar(2) NOT NULL REFERENCES cefr_levels,
  report jsonb NOT NULL, taken_ms bigint NOT NULL, UNIQUE (user_id, taken_ms));

CREATE TABLE courses (id varchar(40) PRIMARY KEY, level varchar(2) NOT NULL REFERENCES cefr_levels, title varchar(200) NOT NULL);
CREATE TABLE course_modules (id varchar(40) PRIMARY KEY, course_id varchar(40) NOT NULL REFERENCES courses, position smallint NOT NULL, UNIQUE (course_id, position));
CREATE TABLE lessons (
  id varchar(40) PRIMARY KEY REFERENCES course_modules, title varchar(200) NOT NULL, title_fr varchar(200) NOT NULL,
  published boolean NOT NULL DEFAULT true, revision bigint NOT NULL DEFAULT 0, updated_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX lessons_revision ON lessons (revision);
CREATE TABLE lesson_content (lesson_id varchar(40) PRIMARY KEY REFERENCES lessons, data jsonb NOT NULL);
CREATE TABLE exercises (id varchar(60) PRIMARY KEY, lesson_id varchar(40) REFERENCES lessons, kind varchar(20) NOT NULL, skill varchar(20) NOT NULL);
CREATE INDEX exercises_lesson ON exercises (lesson_id);
CREATE TABLE exercise_questions (exercise_id varchar(60) PRIMARY KEY REFERENCES exercises ON DELETE CASCADE, prompt text NOT NULL, explanation text NOT NULL);
CREATE TABLE exercise_answers (exercise_id varchar(60) NOT NULL REFERENCES exercises ON DELETE CASCADE, position smallint NOT NULL, answer text NOT NULL, PRIMARY KEY (exercise_id, position));
CREATE TABLE vocabulary (
  id varchar(80) PRIMARY KEY, word varchar(120) NOT NULL, domain varchar(60) NOT NULL, level varchar(2) NOT NULL REFERENCES cefr_levels,
  data jsonb NOT NULL, revision bigint NOT NULL DEFAULT 0);
CREATE INDEX vocabulary_domain ON vocabulary (domain);
CREATE INDEX vocabulary_revision ON vocabulary (revision);
CREATE TABLE grammar_topics (title varchar(120) PRIMARY KEY, level varchar(2) NOT NULL REFERENCES cefr_levels, data jsonb NOT NULL);
CREATE TABLE listening_materials (id varchar(40) PRIMARY KEY, level varchar(2) NOT NULL REFERENCES cefr_levels, data jsonb NOT NULL);

CREATE TABLE learning_events (
  user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, id varchar(40) NOT NULL, seq bigint NOT NULL, type varchar(20) NOT NULL, ref varchar(80) NOT NULL,
  skill varchar(20), score double precision CHECK (score BETWEEN 0 AND 1), duration_ms bigint NOT NULL CHECK (duration_ms >= 0), at_ms bigint NOT NULL, topic varchar(80),
  PRIMARY KEY (user_id, id));
CREATE INDEX learning_events_seq ON learning_events (user_id, seq);
CREATE INDEX learning_events_at ON learning_events (at_ms);
CREATE TABLE vocabulary_reviews (
  user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, word_id varchar(80) NOT NULL, seq bigint NOT NULL, ease double precision NOT NULL, interval_days int NOT NULL,
  repetitions int NOT NULL, lapses int NOT NULL, due_ms bigint NOT NULL, updated_ms bigint NOT NULL, PRIMARY KEY (user_id, word_id));
CREATE INDEX vocabulary_reviews_seq ON vocabulary_reviews (user_id, seq);
CREATE TABLE learning_progress (
  user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, lesson_id varchar(40) NOT NULL, best_score double precision NOT NULL, attempts int NOT NULL, PRIMARY KEY (user_id, lesson_id));
CREATE TABLE daily_learning_plans (user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, day date NOT NULL, data jsonb NOT NULL, PRIMARY KEY (user_id, day));
CREATE TABLE achievements (user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, badge varchar(40) NOT NULL, earned_at timestamptz NOT NULL DEFAULT now(), PRIMARY KEY (user_id, badge));

CREATE TABLE conversation_sessions (
  id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, scenario_id varchar(60) NOT NULL, category varchar(60) NOT NULL, learner_messages int NOT NULL, created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX conversation_sessions_user ON conversation_sessions (user_id, created_at);
CREATE TABLE conversation_messages (
  id bigserial PRIMARY KEY, session_id uuid NOT NULL REFERENCES conversation_sessions ON DELETE CASCADE, from_learner boolean NOT NULL, body text NOT NULL, created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX conversation_messages_session ON conversation_messages (session_id);
CREATE TABLE conversation_evaluations (
  session_id uuid PRIMARY KEY REFERENCES conversation_sessions ON DELETE CASCADE, fluency smallint NOT NULL, coherence smallint NOT NULL, vocabulary smallint NOT NULL, grammar smallint NOT NULL);
CREATE TABLE speaking_sessions (id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, accuracy smallint, provider varchar(40) NOT NULL, created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX speaking_sessions_user ON speaking_sessions (user_id);
CREATE TABLE writing_submissions (
  id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, document_type varchar(80) NOT NULL, tone varchar(20) NOT NULL, characters int NOT NULL, created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX writing_submissions_user ON writing_submissions (user_id, created_at);
CREATE TABLE writing_corrections (submission_id uuid NOT NULL REFERENCES writing_submissions ON DELETE CASCADE, category varchar(40) NOT NULL, occurrences int NOT NULL, PRIMARY KEY (submission_id, category));

CREATE TABLE certificates (
  number varchar(24) PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, path varchar(30) NOT NULL, title varchar(80) NOT NULL, level varchar(2) NOT NULL REFERENCES cefr_levels,
  holder varchar(120) NOT NULL, issued_at timestamptz NOT NULL DEFAULT now(), revoked_at timestamptz, UNIQUE (user_id, path));
CREATE TABLE notifications (id bigserial PRIMARY KEY, user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, kind varchar(40) NOT NULL, created_at timestamptz NOT NULL DEFAULT now(), read_at timestamptz);
CREATE INDEX notifications_user ON notifications (user_id);
CREATE TABLE ai_usage (user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE, day date NOT NULL, calls int NOT NULL, PRIMARY KEY (user_id, day));
CREATE TABLE audit_log (id bigserial PRIMARY KEY, actor uuid, action varchar(60) NOT NULL, target varchar(100) NOT NULL, at timestamptz NOT NULL DEFAULT now());
