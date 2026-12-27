-- 12: 面试记录（会话）扩展 —— 支持「凭邀请码进入」的考试，并挂录像
-- 设计要点：
--   1) 一条会话 = 一次真实的考试过程，session_id 是业务唯一键（前端路径、录像路径都用它）；
--   2) appointment_id 是「逻辑外键」：不建数据库外键，因为记录是历史数据，
--      约面被删/被改也不能让记录跟着消失或置空；候选人姓名/手机号在这里冗余快照，保证记录可读；
--   3) 一个约面可以有多条会话（掉线重进、重考），但同一时刻只应有一条 IN_PROGRESS；
--   4) 计划时长（duration_minutes）和实际时长（duration_seconds）分开存：
--      前者来自面试配置快照，用于展示“应考多久”，后者是真实用掉的秒数；
--   5) 录像只存 MinIO 对象键（video_object_key），不存完整 URL：桶保持私有，
--      播放时后端按 sessionId 换临时签名 URL。对象键规则 interview/{sessionId}/recording.webm，
--      路径里带 sessionId，保证「从会话记录一定能找到录像」。

ALTER TABLE voice_interview_session
    ALTER COLUMN user_id DROP NOT NULL;

ALTER TABLE voice_interview_session
    ADD COLUMN IF NOT EXISTS appointment_id   BIGINT,
    ADD COLUMN IF NOT EXISTS candidate_name   VARCHAR(50),
    ADD COLUMN IF NOT EXISTS candidate_phone  VARCHAR(20),
    ADD COLUMN IF NOT EXISTS start_time       TIMESTAMP,
    ADD COLUMN IF NOT EXISTS end_time         TIMESTAMP,
    ADD COLUMN IF NOT EXISTS duration_minutes INTEGER,
    ADD COLUMN IF NOT EXISTS duration_seconds INTEGER,
    ADD COLUMN IF NOT EXISTS video_object_key VARCHAR(255),
    ADD COLUMN IF NOT EXISTS video_size       BIGINT,
    ADD COLUMN IF NOT EXISTS video_status     VARCHAR(20) NOT NULL DEFAULT 'NONE',
    ADD COLUMN IF NOT EXISTS video_upload_time TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_voice_session_appointment
    ON voice_interview_session (appointment_id);

CREATE INDEX IF NOT EXISTS idx_voice_session_start
    ON voice_interview_session (start_time DESC);

COMMENT ON COLUMN voice_interview_session.session_id        IS '会话业务键（UUID），前端路径参数与录像对象路径都用它';
COMMENT ON COLUMN voice_interview_session.appointment_id    IS '逻辑外键 → appointment.id；自助面试为空，不建数据库外键以保留历史';
COMMENT ON COLUMN voice_interview_session.candidate_name    IS '候选人姓名快照（约面可改可删，记录不可变）';
COMMENT ON COLUMN voice_interview_session.candidate_phone   IS '候选人手机号快照';
COMMENT ON COLUMN voice_interview_session.start_time        IS '进入考试、开始录像的时间';
COMMENT ON COLUMN voice_interview_session.end_time          IS '结束考试的时间';
COMMENT ON COLUMN voice_interview_session.duration_minutes  IS '计划时长快照（来自面试配置：15/20/30/45）';
COMMENT ON COLUMN voice_interview_session.duration_seconds  IS '实际用时（秒），结束时由前端上报/后端计算';
COMMENT ON COLUMN voice_interview_session.video_object_key  IS 'MinIO 对象键：interview/{sessionId}/recording.webm';
COMMENT ON COLUMN voice_interview_session.video_size        IS '录像字节数';
COMMENT ON COLUMN voice_interview_session.video_status      IS 'NONE 未录 / UPLOADING 上传中 / READY 可播放 / FAILED 失败';
COMMENT ON COLUMN voice_interview_session.video_upload_time IS '录像上传完成时间';
COMMENT ON COLUMN voice_interview_session.session_status    IS 'CREATED 已登记 / IN_PROGRESS 考试中 / FINISHED 已结束 / ABORTED 中途放弃';
COMMENT ON TABLE  voice_interview_session IS '面试记录：一次考试一条；约面凭码进入时挂 appointment_id，自助面试只有 user_id';