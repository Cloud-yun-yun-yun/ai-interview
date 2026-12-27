/*
 ============================================================================
  模型配置表 model_config + 语音面试配置瘦身
  目标库：interview_platform（localhost:5433）
  执行：
    docker cp 本文件 postgresql:/tmp/02_model_config.sql
    docker exec postgresql psql -U postgres -d interview_platform -v ON_ERROR_STOP=1 \
      -f /tmp/02_model_config.sql
  说明：
    1. 目前只接阿里云百炼，provider 固定 aliyun，模型固定 Qwen3.8-Omni-Flash-Realtime。
    2. voice_interview_config 去掉模型相关字段（chat_model / voice_workspace_id），
       改为 model_config_id 引用；为空表示使用默认模型配置。
    3. 可重复执行。
 ============================================================================
*/

-- ===================== 1. 模型配置 =====================
CREATE TABLE IF NOT EXISTS model_config (
  id             bigserial PRIMARY KEY,
  provider       varchar(32)  NOT NULL DEFAULT 'aliyun',
  api_key_cipher text         NOT NULL,
  key_mask       varchar(32)  NOT NULL,
  workspace_id   varchar(64),
  status         varchar(16)  NOT NULL DEFAULT 'ACTIVE',
  is_default     boolean      NOT NULL DEFAULT false,
  last_used_at   timestamp,
  create_by      bigint,
  create_time    timestamp    NOT NULL DEFAULT now(),
  update_time    timestamp    NOT NULL DEFAULT now(),
  CONSTRAINT ck_model_config_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

COMMENT ON TABLE  model_config IS '模型配置：管理端在「API Key 配置」页维护，Key 加密存储';
COMMENT ON COLUMN model_config.provider       IS '服务商，当前固定 aliyun（阿里云百炼）';
COMMENT ON COLUMN model_config.api_key_cipher IS 'API Key 密文，格式 v1:base64(iv):base64(cipher)，AES-256-GCM';
COMMENT ON COLUMN model_config.key_mask       IS '脱敏展示，如 sk-****3f2a，列表和详情只返回它';
COMMENT ON COLUMN model_config.workspace_id   IS '百炼业务空间 ID（ws- 开头），实时语音 WSS 域名前缀';
COMMENT ON COLUMN model_config.status         IS 'ACTIVE / DISABLED';
COMMENT ON COLUMN model_config.is_default     IS '是否默认配置，同一 provider 只允许一个';
COMMENT ON COLUMN model_config.last_used_at   IS '最近一次被调用时间';

-- 同一 provider 只能有一个默认配置
CREATE UNIQUE INDEX IF NOT EXISTS uk_model_config_default
  ON model_config(provider) WHERE is_default;

-- ===================== 2. 语音面试配置瘦身 =====================
ALTER TABLE voice_interview_config
  DROP COLUMN IF EXISTS chat_model,
  DROP COLUMN IF EXISTS voice_workspace_id;

ALTER TABLE voice_interview_config
  ADD COLUMN IF NOT EXISTS model_config_id bigint REFERENCES model_config(id);

COMMENT ON COLUMN voice_interview_config.model_config_id
  IS '使用的模型配置，空表示用 provider 的默认配置';

CREATE INDEX IF NOT EXISTS idx_voice_config_model ON voice_interview_config(model_config_id);