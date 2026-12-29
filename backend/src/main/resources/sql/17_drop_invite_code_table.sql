-- 17: 废弃独立的 invite_code 表，邀请码成为 appointment 自身字段
-- 规则：
--   1. 一条约面创建时自动生成唯一邀请码并写入 appointment.invite_code，建单即「已约面（CONFIRMED）」；
--   2. 一码一人、终身属于这条约面：完成面试后仍保留该码作为历史记录，不再有「释放/复用」概念；
--   3. 删除约面直接删除记录，邀请码随之消失，不再维护可用码池；
--   4. 移除 /api/admin/invite-code/** 邀请码管理接口与页面。
-- 可重复执行。

-- 1) 为历史上还没邀请码的约面补齐邀请码（10 位 Crockford Base32，与后端 InviteCodeGenerator 字符集一致），并转已约面
UPDATE appointment a
SET invite_code = (
        SELECT string_agg(
                       substr('0123456789ABCDEFGHJKMNPQRSTVWXYZ',
                              (get_byte(decode(md5(random()::text || clock_timestamp()::text || a.id::text), 'hex'), g) % 32) + 1,
                              1),
                       '')
        FROM generate_series(0, 9) AS g
    ),
    status = CASE WHEN a.status = 'PENDING' THEN 'CONFIRMED' ELSE a.status END
WHERE a.invite_code IS NULL OR a.invite_code = '';

COMMENT ON COLUMN appointment.invite_code IS '该约面的专属邀请码（归一化原文，大写无分隔符），建单时自动生成，一码一人';

-- 2) 唯一约束覆盖全部非空邀请码（不再有完成释放后复用的情况）
DROP INDEX IF EXISTS uk_appointment_invite_code;
CREATE UNIQUE INDEX uk_appointment_invite_code
    ON appointment (invite_code)
    WHERE invite_code IS NOT NULL;

-- 3) 删除独立邀请码表
DROP TABLE IF EXISTS invite_code;