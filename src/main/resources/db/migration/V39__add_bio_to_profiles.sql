-- 프로필 자기소개 한 줄(50자 이하, 비우면 null). 다른 사람에게 보이는 글이라 저장 뒤 AI 자동 검수를 하고,
-- 걸리거나 운영자가 숨기면 bio_hidden_at을 남긴다. 숨긴 자기소개는 본인에게만 보인다.
alter table profiles add column bio varchar(50);
alter table profiles add column bio_hidden_at timestamptz;

-- 자기소개 자동 검수 신고. targetId는 사용자 ID이고 자동 검수로만 들어온다.
alter table reports drop constraint ck_reports_target_type;
alter table reports add constraint ck_reports_target_type check (target_type in ('DIARY', 'USER', 'CORRECTION', 'GROUP', 'COMMENT', 'AI_PROFILE', 'BIO'));
