-- 09: 邀请码加「启用/禁用」开关
-- 语义：一个码对应「一类候选人」而不是某一个人，能否使用由三件事决定
--   1) enabled = true（人工开关，优先级最高：停用、码泄漏时一键关掉，不用改有效期）
--   2) expire_at 未过期
--   3) used_count < max_uses（max_uses 为空表示不限）
-- 三步都在兑换/发码时现算，不再单独存 status 列，避免过期状态需要定时任务刷新。

ALTER TABLE invite_code
    ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT TRUE;

COMMENT ON COLUMN invite_code.enabled IS '是否启用：false=手动禁用，优先级高于过期与用尽';

CREATE INDEX IF NOT EXISTS idx_invite_code_enabled ON invite_code (enabled);

-- 历史数据：全部视为启用
UPDATE invite_code SET enabled = TRUE WHERE enabled IS NULL;