-- 11: 一码一人 —— 关系反转
-- 之前：invite_code.voice_config_id（码带配置）+ appointment.invite_code_id（码可服务多条约面）
--   问题：配置是「考什么」，属于一次具体的面试计划；挂在码上等于让所有用这个码的人共享同一套参数，
--        而唯一能区分“谁是谁”的只剩手机号这类隐私字段，语义和隐私都不对。
-- 现在：
--   * 配置只挂在约面（appointment.voice_config_id），一次面试一套参数，天然唯一；
--   * 码不带配置、不带人，只有自己的属性（enabled / expire_at）；
--   * 码被某条约面占用时写 invite_code.appointment_id + used_at，唯一索引保证一个码只能给一个人；
--   * appointment 不再需要 invite_code_id，关系只由码这边单向指向约面，避免两处真相。

-- 1) appointment 侧：去掉 invite_code_id 及其外键、索引
ALTER TABLE appointment DROP CONSTRAINT IF EXISTS fk_appointment_invite;
DROP INDEX IF EXISTS idx_appointment_invite;
ALTER TABLE appointment DROP COLUMN IF EXISTS invite_code_id;

 COMMENT ON COLUMN appointment.voice_config_id IS '这次面试用哪套配置：方向/音色/时长/模型，一码一人后它就是唯一的考试参数来源';

-- 2) invite_code 侧：去掉配置，改成“我占用了哪条约面”
ALTER TABLE invite_code DROP CONSTRAINT IF EXISTS invite_code_voice_config_id_fkey;
DROP INDEX IF EXISTS idx_invite_code_config;
ALTER TABLE invite_code DROP COLUMN IF EXISTS voice_config_id;

ALTER TABLE invite_code ADD COLUMN IF NOT EXISTS appointment_id BIGINT;
ALTER TABLE invite_code ADD COLUMN IF NOT EXISTS used_at        TIMESTAMP;

ALTER TABLE invite_code DROP CONSTRAINT IF EXISTS fk_invite_code_appointment;
ALTER TABLE invite_code ADD CONSTRAINT fk_invite_code_appointment
    FOREIGN KEY (appointment_id) REFERENCES appointment (id) ON DELETE SET NULL;

-- 一个码最多占用一条约面；空值不参与唯一性，未占用的码可以有很多个
CREATE UNIQUE INDEX IF NOT EXISTS uk_invite_code_appointment ON invite_code (appointment_id);

COMMENT ON COLUMN invite_code.appointment_id IS '被哪条约面占用；非空 = 已分配给人，不能再发给别人';
COMMENT ON COLUMN invite_code.used_at        IS '分配给人的时间（发码时写入）；释放后清空';
COMMENT ON TABLE  invite_code IS '邀请码：一码一人；自身状态 = enabled + expire_at，占用状态 = appointment_id/used_at';