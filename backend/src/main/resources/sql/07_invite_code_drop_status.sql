-- 07 邀请码去掉 status
-- 结论：邀请码不需要状态机。是否可用 = 未过期 且 未用满次数，全部可推导；
-- 真要让某个码立刻失效，直接删码（约面表的 invite_code_id 会被置空）或把 expire_at 改到过去。
-- 可重复执行

ALTER TABLE invite_code DROP CONSTRAINT IF EXISTS ck_invite_code_status;

DROP INDEX IF EXISTS idx_invite_code_status;

-- 状态列没了，改成按有效期查（列表/兑换都要判断是否过期）
CREATE INDEX IF NOT EXISTS idx_invite_code_expire ON invite_code (expire_at);

ALTER TABLE invite_code DROP COLUMN IF EXISTS status;

COMMENT ON TABLE invite_code IS '邀请码：绑定一套语音面试配置，不绑人、可多人使用；可用性由 expire_at + max_uses/used_count 推导';