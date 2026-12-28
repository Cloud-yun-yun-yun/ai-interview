-- 14: 企业面试对话记忆表
-- 背景：
--   interview_memory 是「个人自助面试」的 AI 历史提问，按 user_id + direction 给提示词做记忆注入；
--   企业正式考试需要留存「AI 问了什么、候选人答了什么（文字版）」，并按约面 / 邀请码归属，单独建表。
-- 说明：
--   候选人回答文字版来自全模态模型的输入音频转写（conversation.item.input_audio_transcription.completed），
--   模型侧拿不到时只存 AI 问题即可；role 固定 AI / USER。

CREATE TABLE IF NOT EXISTS interview_dialogue (
    id             BIGSERIAL PRIMARY KEY,
    -- 逻辑外键 → appointment.id：不建库级外键，约面删改不影响历史对话
    appointment_id BIGINT      NOT NULL,
    -- 该约面占用的邀请码（归一化原文，大写无分隔符）
    invite_code    VARCHAR(32),
    -- 考试会话 id → interview_record.session_id
    session_id     VARCHAR(64) NOT NULL,
    -- 身份：AI 面试官 / USER 候选人
    role           VARCHAR(8)  NOT NULL,
    content        TEXT        NOT NULL,
    create_time    TIMESTAMP   NOT NULL DEFAULT now(),
    CONSTRAINT ck_interview_dialogue_role CHECK (role IN ('AI', 'USER'))
);

COMMENT ON TABLE  interview_dialogue IS '企业面试对话记忆：AI 提问与候选人回答（文字版），按约面 / 邀请码归属';
COMMENT ON COLUMN interview_dialogue.appointment_id IS '逻辑外键 → appointment.id';
COMMENT ON COLUMN interview_dialogue.invite_code    IS '关联邀请码（归一化原文）';
COMMENT ON COLUMN interview_dialogue.session_id     IS '考试会话 id → interview_record.session_id';
COMMENT ON COLUMN interview_dialogue.role           IS '身份：AI 面试官 / USER 候选人';
COMMENT ON COLUMN interview_dialogue.content        IS '文字内容（AI 问题原文 / 候选人回答转写）';

CREATE INDEX IF NOT EXISTS idx_interview_dialogue_session
    ON interview_dialogue (session_id, id);
CREATE INDEX IF NOT EXISTS idx_interview_dialogue_appointment
    ON interview_dialogue (appointment_id);