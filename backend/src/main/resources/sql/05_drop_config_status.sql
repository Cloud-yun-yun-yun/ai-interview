/*
 ============================================================================
  语音面试配置去掉 status（草稿/发布/归档）字段
  目标库：interview_platform（localhost:5433）
  执行：
    docker cp 本文件 postgresql:/tmp/05_drop_config_status.sql
    docker exec postgresql psql -U postgres -d interview_platform -v ON_ERROR_STOP=1 \
      -f /tmp/05_drop_config_status.sql
  说明：配置创建后即可用，不需要发布态；删除列会连带删除索引与 CHECK 约束。
        可重复执行。
 ============================================================================
*/

ALTER TABLE voice_interview_config DROP COLUMN IF EXISTS status;
ALTER TABLE voice_interview_config DROP CONSTRAINT IF EXISTS ck_voice_config_status;
DROP INDEX IF EXISTS idx_voice_config_status;