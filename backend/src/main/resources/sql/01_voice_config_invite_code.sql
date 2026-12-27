/*
 ============================================================================
  企业端第一批表：语音面试配置 + 邀请码
  目标库：interview_platform（localhost:5433）
  执行方式：
    docker cp 本文件 postgresql:/tmp/01_voice_config_invite_code.sql
    docker exec postgresql psql -U postgres -d interview_platform -v ON_ERROR_STOP=1 \
      -f /tmp/01_voice_config_invite_code.sql
  说明：
    1. 面试配置与面试会话是两张表，配置可改，会话走快照（下一步建）。
    2. 邀请码一个码绑一个配置，不绑人；一码可多人用，有效期到期即失效。
    3. 邀请码可重复执行（CREATE TABLE IF NOT EXISTS），不会清数据。
 ============================================================================
*/

-- ===================== 1. 语音面试配置 =====================
CREATE TABLE IF NOT EXISTS voice_interview_config (
  id                  bigserial PRIMARY KEY,
  config_name         varchar(100) NOT NULL,
  direction_id        varchar(32)  NOT NULL,
  direction_name      varchar(100) NOT NULL,
  jd_text             text,
  resume_id           bigint,
  resume_name         varchar(200),
  voice               varchar(32)  NOT NULL DEFAULT 'Tina',
  chat_model          varchar(64)  NOT NULL DEFAULT 'qwen3.7-flash',
  voice_workspace_id  varchar(64),
  prompt_override     text,
  duration_minutes    int,
  status              varchar(16)  NOT NULL DEFAULT 'DRAFT',
  version             int          NOT NULL DEFAULT 1,
  remark              varchar(255),
  create_by           bigint,
  create_time         timestamp    NOT NULL DEFAULT now(),
  update_time         timestamp    NOT NULL DEFAULT now(),
  CONSTRAINT ck_voice_config_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

COMMENT ON TABLE  voice_interview_config IS '语音面试配置：管理端预置的考试规则（与会话表分离，可修改）';
COMMENT ON COLUMN voice_interview_config.config_name    IS '配置名称，管理端展示用，如「Java 后端-校招-标准场」';
COMMENT ON COLUMN voice_interview_config.direction_id   IS '面试方向：frontend/backend/fullstack/custom';
COMMENT ON COLUMN voice_interview_config.direction_name IS '方向名称（冗余展示）';
COMMENT ON COLUMN voice_interview_config.jd_text        IS '自定义 JD 文本，direction_id=custom 时使用';
COMMENT ON COLUMN voice_interview_config.resume_id      IS '默认简历 id（引用 resume.id），可空；实际考试以会话绑定为准';
COMMENT ON COLUMN voice_interview_config.resume_name    IS '默认简历名称（冗余展示）';
COMMENT ON COLUMN voice_interview_config.voice          IS '面试官音色：Tina/Cici/Ryan/Katerina';
COMMENT ON COLUMN voice_interview_config.chat_model     IS '文本对话模型：qwen3.7-flash/qwen3.7-max';
COMMENT ON COLUMN voice_interview_config.voice_workspace_id IS '百炼业务空间 ID（实时语音 WSS 域名前缀），可空';
COMMENT ON COLUMN voice_interview_config.prompt_override IS '自定义系统提示词，为空则用 prompts/{direction_id}.txt';
COMMENT ON COLUMN voice_interview_config.duration_minutes IS '考试时长（分钟），空=不限时';
COMMENT ON COLUMN voice_interview_config.status         IS '状态：DRAFT/PUBLISHED/ARCHIVED，仅 PUBLISHED 可被邀请码绑定';
COMMENT ON COLUMN voice_interview_config.version        IS '版本号，每次修改 +1，供会话快照追溯';
COMMENT ON COLUMN voice_interview_config.create_by      IS '创建人（admin_user.id，管理端账号表待建）';

CREATE INDEX IF NOT EXISTS idx_voice_config_status ON voice_interview_config(status);

-- ===================== 2. 邀请码 =====================
CREATE TABLE IF NOT EXISTS invite_code (
  id              bigserial PRIMARY KEY,
  code            varchar(32) NOT NULL,
  voice_config_id bigint      NOT NULL REFERENCES voice_interview_config(id),
  status          varchar(16) NOT NULL DEFAULT 'ACTIVE',
  max_uses        int,
  used_count      int         NOT NULL DEFAULT 0,
  expire_at       timestamp,
  last_used_at    timestamp,
  last_used_phone varchar(20),
  remark          varchar(255),
  create_by       bigint,
  create_time     timestamp   NOT NULL DEFAULT now(),
  update_time     timestamp   NOT NULL DEFAULT now(),
  CONSTRAINT uk_invite_code UNIQUE (code),
  CONSTRAINT ck_invite_code_status CHECK (status IN ('ACTIVE', 'DISABLED')),
  CONSTRAINT ck_invite_code_uses CHECK (max_uses IS NULL OR used_count <= max_uses)
);

COMMENT ON TABLE  invite_code IS '邀请码：一个码绑定一个语音面试配置，不绑定人，可多人使用';
COMMENT ON COLUMN invite_code.code            IS '邀请码原文（大写、不含分隔符），展示时每 4 位加 -';
COMMENT ON COLUMN invite_code.voice_config_id IS '绑定的语音面试配置';
COMMENT ON COLUMN invite_code.status          IS '状态：ACTIVE 可用 / DISABLED 手动停用；是否过期看 expire_at';
COMMENT ON COLUMN invite_code.max_uses        IS '最大使用次数，空=不限';
COMMENT ON COLUMN invite_code.used_count      IS '已使用次数';
COMMENT ON COLUMN invite_code.expire_at       IS '有效期截止时间，空=长期有效';
COMMENT ON COLUMN invite_code.last_used_at    IS '最近一次使用时间（审计用）';
COMMENT ON COLUMN invite_code.last_used_phone IS '最近一次使用的手机号（审计用，人员绑定以会话表为准）';

CREATE INDEX IF NOT EXISTS idx_invite_code_config ON invite_code(voice_config_id);
CREATE INDEX IF NOT EXISTS idx_invite_code_status ON invite_code(status, expire_at);