-- 프로필 종이별 보관함. 사람 교정을 끝내면 별이 쌓이고(star_collected_at = null), 본인이 별을 눌러 하나씩 보관함에 옮기면
-- 그 시각을 남긴다. 교정한 일기 수는 옮긴 별만 센다. 이 기능 전에 한 교정은 모두 옮긴 것으로 본다.
alter table corrections add column star_collected_at timestamptz;

update corrections set star_collected_at = created_at where corrector_id is not null;

create index idx_corrections_corrector_star_uncollected on corrections (corrector_id, id)
	where star_collected_at is null;
