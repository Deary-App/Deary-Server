-- AI 교정 설정: 기다리는 시간만 둔다. 켜짐 여부는 AI_CORRECTION 약관의 최신 동의가 기준이다.
-- 행이 없으면 기본값(1일)으로 본다.
create table ai_correction_settings (
    user_id bigint primary key references users (id) on delete cascade,
    waiting_time varchar(10) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint ck_ai_correction_settings_waiting_time check (waiting_time in ('HOURS_12', 'DAY_1', 'DAY_2'))
);
