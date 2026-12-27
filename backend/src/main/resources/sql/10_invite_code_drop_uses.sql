-- 10: 邀请码去掉「使用次数」概念
-- 一个码服务一类候选人，能不能用只看两件事：enabled（是否禁用）+ expire_at（有效期）。
-- 不再限制每个码能进多少人，也就不需要 max_uses / used_count，更不会有「已用尽」状态。
-- 想知道某个码带来了多少人，用 appointment / session 记录去数（业务数据本身就在）。

ALTER TABLE invite_code DROP CONSTRAINT IF EXISTS ck_invite_code_uses;
ALTER TABLE invite_code DROP COLUMN IF EXISTS max_uses;
ALTER TABLE invite_code DROP COLUMN IF EXISTS used_count;

COMMENT ON TABLE invite_code IS '邀请码：一个码服务一类候选人，可用性 = enabled 且 未过期';