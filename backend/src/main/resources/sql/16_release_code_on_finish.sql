-- 16: 约面完成自动释放邀请码 + 已完成约面保留旧邀请码快照
-- 规则：
--   1. 面试正常结束（含超时自动结算）时约面转 COMPLETED，同时释放邀请码：invite_code.appointment_id / used_at 清空，码回到可用池；
--   2. appointment.invite_code 是历史快照，不随释放清空；已完成约面不可再修改，列表仍展示当时使用的码；
--   3. 释放后的码可以再分配给新约面，因此 appointment.invite_code 的唯一约束只覆盖进行中（CONFIRMED）的约面，
--      已完成的约面不参与唯一约束。
-- 可重复执行。

DROP INDEX IF EXISTS uk_appointment_invite_code;
CREATE UNIQUE INDEX IF NOT EXISTS uk_appointment_invite_code
  ON appointment (invite_code)
  WHERE invite_code IS NOT NULL AND status = 'CONFIRMED';

-- 历史数据对齐：已结束（已完成 / 已取消）的约面释放其邀请码占用，但保留 appointment.invite_code 快照
UPDATE invite_code ic
SET appointment_id = NULL,
    used_at = NULL
FROM appointment a
WHERE ic.appointment_id = a.id
  AND a.status IN ('COMPLETED', 'CANCELLED');