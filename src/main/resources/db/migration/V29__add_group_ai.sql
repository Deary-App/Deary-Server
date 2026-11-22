-- 그룹 AI: 그룹마다 AI 프로필(이름·사진·말투)과 기다리는 시간을 둔다. 그룹장만 바꾼다.
alter table groups add column ai_waiting_time varchar(10) not null default 'DAY_1';
alter table groups add constraint ck_groups_ai_waiting_time check (ai_waiting_time in ('HOURS_12', 'DAY_1', 'DAY_2'));

-- AI 프로필은 사용자 소유이거나 그룹 소유다(둘 중 하나만).
alter table ai_profiles alter column user_id drop not null;
alter table ai_profiles add column group_id bigint references groups (id) on delete cascade;
alter table ai_profiles add constraint uk_ai_profiles_group unique (group_id);
alter table ai_profiles add constraint ck_ai_profiles_owner check ((user_id is null) <> (group_id is null));

-- 그룹 하나에만 보낸 기록을 그룹 AI가 교정했으면 그 그룹. 결과는 멤버 모두에게 그룹 AI로 보인다.
alter table corrections add column ai_group_id bigint references groups (id) on delete set null;
