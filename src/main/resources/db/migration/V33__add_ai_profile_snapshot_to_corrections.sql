-- AI 교정마다 교정한 시점의 AI 이름·사진을 고정한다. AI 프로필을 바꿔도 과거 교정은 그대로 보인다.
-- 사람 교정 행은 비워 둔다. 기본 사진이면 ai_image_path가 비어 있다.
alter table corrections add column ai_name varchar(20);
alter table corrections add column ai_image_path varchar(255);
alter table corrections add constraint ck_corrections_ai_profile check (ai or (ai_name is null and ai_image_path is null));

-- 기존 AI 교정은 지금 AI 프로필 값으로 채운다. 프로필을 저장한 적이 없어 못 채운 행은 응답할 때 현재 프로필(기본값)을 쓴다.
update corrections c
set ai_name = p.name, ai_image_path = p.image_path
from ai_profiles p
where c.ai and c.ai_group_id is not null and p.group_id = c.ai_group_id;

update corrections c
set ai_name = p.name, ai_image_path = p.image_path
from correction_requests r
join diaries d on d.id = r.diary_id
join ai_profiles p on p.user_id = d.user_id
where c.ai and c.ai_group_id is null and r.id = c.request_id;

-- 운영자가 AI 사진을 내리면 그 사진을 쓴 과거 AI 교정에서도 내린다.
create index idx_corrections_ai_image_path on corrections (ai_image_path) where ai_image_path is not null;

-- 내 AI(이름·사진·말투)도 다른 사람에게 보이므로 자동 검수 신고 대상에 넣는다. target_id는 사용자 ID다.
alter table reports drop constraint ck_reports_target_type;
alter table reports add constraint ck_reports_target_type check (target_type in ('DIARY', 'USER', 'CORRECTION', 'GROUP', 'COMMENT', 'AI_PROFILE'));
