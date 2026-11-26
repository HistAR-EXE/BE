ALTER TABLE experience_feedback ADD COLUMN IF NOT EXISTS public_avatar text, ADD COLUMN IF NOT EXISTS photos text NOT NULL DEFAULT '';
