-- 13: 面试记录与企业自助会话拆表
-- 背景：
--   voice_interview_session 是「个人自助体验」——不计时、不看过程，只登记方向/简历，用来练手；
--   企业端约面是「正式考试」——要计时、要留过程、之后还要录像/更完整的记录，
--   两者生命周期与字段完全不是一个量级，混在一张表里会让自助数据背上企业字段。
-- 做法：把 12 加到 voice_interview_session 上的企业字段全部撤掉，单独建 interview_record。

-- 1) 回退 voice_interview_session：删掉企业字段，user_id 恢复非空
ALTER TABLE voice_interview_session
    DROP COLUMN IF EXISTS appointment_id,
    DROP COLUMN IF EXISTS candidate_name,
    DROP COLUMN IF EXISTS candidate_phone,
    DROP COLUMN IF EXISTS start_time,
    DROP COLUMN IF EXISTS end_time,
    DROP COLUMN IF EXISTS duration_minutes,
    DROP COLUMN IF EXISTS duration_seconds,
    DROP COLUMN IF EXISTS video_object_key,
    DROP COLUMN IF EXISTS video_size,
    DROP COLUMN IF EXISTS video_status,
    DROP COLUMN IF EXISTS video_upload_time;

DROP INDEX IF EXISTS idx_voice_session_appointment;
DROP INDEX IF EXISTS idx_voice_session_start;

ALTER TABLE voice_interview_session ALTER COLUMN user_id SET NOT NULL;

COMMENT ON TABLE voice_interview_session IS '个人自助面试会话：不计时、无过程记录，仅用于体验';

-- 2) 企业端正式面试记录
CREATE TABLE IF NOT EXISTS interview_record (
    id                BIGSERIAL PRIMARY KEY,
    -- 业务键：前端考试页路径、后续录像对象路径都用它
    session_id        VARCHAR(64)  NOT NULL,
    -- 逻辑外键 → appointment.id：不建数据库外键，约面删改不影响历史记录
    appointment_id    BIGINT       NOT NULL,
    -- 候选人快照：约面以后改了，记录仍是当时那个人
    candidate_name    VARCHAR(50)  NOT NULL,
    candidate_phone   VARCHAR(20)  NOT NULL,
    -- 面试方向 / 简历快照
    direction_id      VARCHAR(32),
    direction_name    VARCHAR(100),
    resume_id         BIGINT,
    resume_name       VARCHAR(100),
    -- 计划时长（配置快照：15/20/30/45）与实际用时（秒）
    duration_minutes  INTEGER,
    duration_seconds  INTEGER,
    -- 考试过程时间
    start_time        TIMESTAMP,
    end_time          TIMESTAMP,
    -- CREATED 已登记 / IN_PROGRESS 考试中 / FINISHED 已结束 / ABORTED 中途放弃
    session_status    VARCHAR(20)  NOT NULL DEFAULT 'CREATED',
    -- 录像占位：本轮只建表，不接上传逻辑
    video_object_key  VARCHAR(255),
    video_size        BIGINT,
    video_status      VARCHAR(20)  NOT NULL DEFAULT 'NONE',
    video_upload_time TIMESTAMP,
    create_time       TIMESTAMP    NOT NULL DEFAULT now(),
    update_time       TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT uk_interview_record_session UNIQUE (session_id),
    CONSTRAINT ck_interview_record_status
        CHECK (session_status IN ('CREATED', 'IN_PROGRESS', 'FINISHED', 'ABORTED')),
    CONSTRAINT ck_interview_record_video_status
        CHECK (video_status IN ('NONE', 'UPLOADING', 'READY', 'FAILED')),
    CONSTRAINT ck_interview_record_duration
        CHECK (duration_seconds IS NULL OR duration_seconds >= 0)
);

CREATE INDEX IF NOT EXISTS idx_interview_record_appointment
    ON interview_record (appointment_id);
CREATE INDEX IF NOT EXISTS idx_interview_record_start
    ON interview_record (start_time DESC);
CREATE INDEX IF NOT EXISTS idx_interview_record_status
    ON interview_record (session_status);

COMMENT ON TABLE  interview_record IS '企业端面试记录：一次正式考试一条，凭邀请码进入时创建';
COMMENT ON COLUMN interview_record.session_id       IS '会话业务键（UUID），考试页路径与录像路径都用它';
COMMENT ON COLUMN interview_record.appointment_id   IS '逻辑外键 → appointment.id（不建库级外键，保留历史）';
COMMENT ON COLUMN interview_record.direction_name   IS '面试方向快照，来自约面的面试配置';
COMMENT ON COLUMN interview_record.duration_minutes IS '计划时长快照（15/20/30/45）';
COMMENT ON COLUMN interview_record.duration_seconds IS '实际用时（秒），考试结束时写入';
COMMENT ON COLUMN interview_record.video_object_key IS 'MinIO 对象键：interview/{sessionId}/recording.webm（预留）';
COMMENT ON COLUMN interview_record.video_status     IS 'NONE / UPLOADING / READY / FAILED（预留）';