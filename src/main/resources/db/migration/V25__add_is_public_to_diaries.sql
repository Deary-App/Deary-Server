-- 기록 공개 범위. true면 전체 공개, false면 나만 보기(그룹 공개는 그룹 기능에서 추가한다).
-- 업데이트 전에 쓴 기록은 전체 공개로 두고, 사용자가 나중에 바꿀 수 있다.
alter table diaries add column is_public boolean not null default true;

create index idx_diaries_public_id on diaries (id desc) where is_public;
