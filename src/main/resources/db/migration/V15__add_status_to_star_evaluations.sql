ALTER TABLE star_evaluations ADD COLUMN evaluation_status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED';
ALTER TABLE star_evaluations ADD COLUMN attempts INTEGER NOT NULL DEFAULT 1;
ALTER TABLE star_evaluations ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE star_evaluations ALTER COLUMN situation_score DROP NOT NULL;
ALTER TABLE star_evaluations ALTER COLUMN task_score DROP NOT NULL;
ALTER TABLE star_evaluations ALTER COLUMN action_score DROP NOT NULL;
ALTER TABLE star_evaluations ALTER COLUMN result_score DROP NOT NULL;
ALTER TABLE star_evaluations ALTER COLUMN final_score DROP NOT NULL;
ALTER TABLE star_evaluations ALTER COLUMN feedback DROP NOT NULL;

-- Former fallback evaluations (fixed 5.0 score) were never real: mark them for reprocessing.
UPDATE star_evaluations
SET evaluation_status = 'FAILED',
    situation_score = NULL, task_score = NULL, action_score = NULL, result_score = NULL,
    final_score = NULL, feedback = NULL
WHERE feedback = 'Avaliação automática indisponível. Score padrão atribuído. A avaliação será reprocessada em breve.'
  AND situation_score = 5.0 AND task_score = 5.0 AND action_score = 5.0 AND result_score = 5.0
  AND final_score = 5.0;

CREATE INDEX idx_star_evaluations_status ON star_evaluations (evaluation_status);
