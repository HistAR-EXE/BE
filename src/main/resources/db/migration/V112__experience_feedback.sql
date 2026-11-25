CREATE TABLE experience_feedback (
    user_id UUID NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
    submission_id UUID NOT NULL,
    tier VARCHAR(32) NOT NULL,
    rating SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    topics TEXT NOT NULL,
    comment VARCHAR(300) NOT NULL,
    public_consent BOOLEAN NOT NULL DEFAULT FALSE,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    source VARCHAR(16) NOT NULL DEFAULT 'WEB',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, submission_id),
    CHECK (NOT published OR (public_consent AND length(trim(comment)) > 0))
);
CREATE INDEX experience_feedback_created_idx ON experience_feedback (created_at DESC);

