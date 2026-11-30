-- The R2 custom domains (media.timelens.asia -> histar-media,
-- demo-media.timelens.asia -> histar-demo-media) are bound to one bucket and
-- serve objects at {host}/{key}. Uploads used to store path-style URLs
-- ({host}/{bucket}/{key}), which return 404 there: broken avatars, creations
-- and panoramas. Rewrite only URLs with that exact host + bucket prefix.
-- (V116 is reserved by the QA-only migration in src/qa/db/migration.)

UPDATE profiles
SET avatar_url = regexp_replace(avatar_url, '^(https://(demo-)?media\.timelens\.asia)/histar-(demo-)?media/', '\1/')
WHERE avatar_url ~ '^https://(demo-)?media\.timelens\.asia/histar-(demo-)?media/';

UPDATE user_creations
SET output_url = regexp_replace(output_url, '^(https://(demo-)?media\.timelens\.asia)/histar-(demo-)?media/', '\1/')
WHERE output_url ~ '^https://(demo-)?media\.timelens\.asia/histar-(demo-)?media/';

UPDATE panoramas
SET image_url = regexp_replace(image_url, '^(https://(demo-)?media\.timelens\.asia)/histar-(demo-)?media/', '\1/')
WHERE image_url ~ '^https://(demo-)?media\.timelens\.asia/histar-(demo-)?media/';

UPDATE media_transcode_jobs
SET input_url = regexp_replace(input_url, '^(https://(demo-)?media\.timelens\.asia)/histar-(demo-)?media/', '\1/')
WHERE input_url ~ '^https://(demo-)?media\.timelens\.asia/histar-(demo-)?media/';

UPDATE media_transcode_jobs
SET output_url = regexp_replace(output_url, '^(https://(demo-)?media\.timelens\.asia)/histar-(demo-)?media/', '\1/')
WHERE output_url ~ '^https://(demo-)?media\.timelens\.asia/histar-(demo-)?media/';
