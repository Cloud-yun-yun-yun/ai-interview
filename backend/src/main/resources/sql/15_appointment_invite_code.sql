-- 15: appointment 冗余邀请码字段
-- 背景：
--   约面列表此前要单独查 invite_code 表再按 appointment_id 拼接邀请码；
--   改为在 appointment 上冗余 invite_code（归一化原文，大写无分隔符），列表直接读本表。
-- 同步规则：
--   发码（occupy）时写入；换码（release + occupy）时先清空再写新码；删除约面（release）时清空并释放码。
-- 说明：可重复执行。

ALTER TABLE appointment ADD COLUMN IF NOT EXISTS invite_code varchar(32);

COMMENT ON COLUMN appointment.invite_code IS '该约面占用的邀请码（归一化原文，大写无分隔符），冗余自 invite_code.code；发码/换码/删除约面时同步维护';

-- 回填：以 invite_code.appointment_id 为准
UPDATE appointment a
SET invite_code = ic.code
FROM invite_code ic
WHERE ic.appointment_id = a.id
  AND (a.invite_code IS NULL OR a.invite_code <> ic.code);

-- 清理已无对应占用的脏数据
UPDATE appointment a
SET invite_code = NULL
WHERE a.invite_code IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM invite_code ic WHERE ic.appointment_id = a.id);

-- 一个码只能对应一条约面
CREATE UNIQUE INDEX IF NOT EXISTS uk_appointment_invite_code
  ON appointment (invite_code) WHERE invite_code IS NOT NULL;