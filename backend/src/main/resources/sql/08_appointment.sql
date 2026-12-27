-- 08 约面表：一条记录 = 一个人一次面试的计划单
-- 关系：
--   appointment -> voice_interview_config (N:1)  这次面试用哪套配置
--   appointment -> candidate_resume       (N:1)  指定简历，可空
--   appointment -> invite_code            (N:1)  发送邀请码后写入，可空；一个码可服务多条约面
-- 邀请码不重复存人：使用人就是约面本身的候选人，邀请码只记录「发给了谁」这条线索。
-- 可重复执行

CREATE TABLE IF NOT EXISTS appointment (
    id               BIGSERIAL PRIMARY KEY,
    candidate_name   VARCHAR(50)  NOT NULL,
    candidate_phone  VARCHAR(20)  NOT NULL,
    voice_config_id  BIGINT       NOT NULL,
    resume_id        BIGINT,
    invite_code_id   BIGINT,
    interview_time   TIMESTAMP,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    remark           VARCHAR(255),
    create_by        BIGINT,
    create_time      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_time      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_appointment_status CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT fk_appointment_config FOREIGN KEY (voice_config_id) REFERENCES voice_interview_config (id),
    CONSTRAINT fk_appointment_resume FOREIGN KEY (resume_id) REFERENCES candidate_resume (id) ON DELETE SET NULL,
    CONSTRAINT fk_appointment_invite FOREIGN KEY (invite_code_id) REFERENCES invite_code (id) ON DELETE SET NULL
);

COMMENT ON TABLE appointment IS '约面：一个人一次面试的计划单';
COMMENT ON COLUMN appointment.candidate_name  IS '候选人姓名';
COMMENT ON COLUMN appointment.candidate_phone IS '候选人手机号，邀请码按这个发';
COMMENT ON COLUMN appointment.voice_config_id IS '面试配置 id（方向/音色/时长/模型）';
COMMENT ON COLUMN appointment.resume_id       IS '候选人简历 id，可空（用配置里默认的考纲）';
COMMENT ON COLUMN appointment.invite_code_id  IS '发送邀请码后绑定的码，可空；码可多人用，所以放这边而不是码表存 appointment_id';
COMMENT ON COLUMN appointment.interview_time  IS '预约面试时间，可空（不排期直接发码）';
COMMENT ON COLUMN appointment.status          IS 'PENDING 待确认 / CONFIRMED 已约面 / COMPLETED 已完成 / CANCELLED 已取消';
COMMENT ON COLUMN appointment.create_by       IS '创建人（逻辑外键 → admin_user.id）';

-- 按人找约面（发码前查重/回访）、按状态排期、按码反查发给了谁
CREATE INDEX IF NOT EXISTS idx_appointment_phone  ON appointment (candidate_phone);
CREATE INDEX IF NOT EXISTS idx_appointment_status ON appointment (status, interview_time DESC);
CREATE INDEX IF NOT EXISTS idx_appointment_config ON appointment (voice_config_id);
CREATE INDEX IF NOT EXISTS idx_appointment_invite ON appointment (invite_code_id);