-- AI 교정: 교정 요청에 AI 예정 시각·시도 횟수·실패 기록을 두고, 교정은 사람 교정자 없이 AI가 남길 수 있게 한다.
-- AI가 교정하는 동안은 status = 'CLAIMED' 이고 claimed_by 가 비어 있다(사람에게는 "교정 중"으로 보인다).
alter table correction_requests add column ai_due_at timestamptz;
alter table correction_requests add column ai_attempt_count int not null default 0;
alter table correction_requests add column ai_failed_at timestamptz;
alter table correction_requests add column ai_failure_notified_at timestamptz;

create index idx_correction_requests_ai_due_at on correction_requests (ai_due_at) where ai_due_at is not null;

alter table corrections alter column corrector_id drop not null;
alter table corrections add column ai boolean not null default false;
alter table corrections add constraint ck_corrections_ai_corrector check (ai = (corrector_id is null));
