-- "교정이 아직 없어요" 알림(AI 교정 안내)은 사람당 한 번만 보낸다. 보낸 시각을 남긴다.
alter table ai_correction_settings add column nudge_sent_at timestamptz;
