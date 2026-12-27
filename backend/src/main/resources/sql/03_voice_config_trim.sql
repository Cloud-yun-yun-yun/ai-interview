/*
 ============================================================================
  语音面试配置收敛：去掉简历/提示词覆盖/创建人，时长限定 15/20/30/45
  目标库：interview_platform（localhost:5433）
  执行：
    docker cp 本文件 postgresql:/tmp/03_voice_config_trim.sql
    docker exec postgresql psql -U postgres -d interview_platform -v ON_ERROR_STOP=1 \
      -f /tmp/03_voice_config_trim.sql
  说明：表内无数据，直接 DROP 列安全；可重复执行。
 ============================================================================
*/

ALTER TABLE voice_interview_config
  DROP COLUMN IF EXISTS prompt_override,
  DROP COLUMN IF EXISTS resume_id,
  DROP COLUMN IF EXISTS resume_name,
  DROP COLUMN IF EXISTS create_by;

-- 时长固定档位：15 / 20 / 30 / 45 分钟，默认 30
ALTER TABLE voice_interview_config
  ALTER COLUMN duration_minutes SET DEFAULT 30;

UPDATE voice_interview_config SET duration_minutes = 30 WHERE duration_minutes IS NULL;

ALTER TABLE voice_interview_config
  ALTER COLUMN duration_minutes SET NOT NULL;

ALTER TABLE voice_interview_config
  DROP CONSTRAINT IF EXISTS ck_voice_config_duration;

ALTER TABLE voice_interview_config
  ADD CONSTRAINT ck_voice_config_duration
  CHECK (duration_minutes IN (15, 20, 30, 45));

COMMENT ON COLUMN voice_interview_config.duration_minutes
  IS '考试时长（分钟），固定档位 15/20/30/45，默认 30';