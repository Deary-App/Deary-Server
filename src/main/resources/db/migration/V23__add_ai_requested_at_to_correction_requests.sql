-- AI에게 바로 받기·나만 보기 자동 교정처럼 하루 횟수에 세는 AI 교정을 요청한 시각.
-- 하루 횟수는 오늘 요청했고 실패하지 않은(AI가 교정했거나 아직 진행 중인) 요청 수로 센다.
alter table correction_requests add column ai_requested_at timestamptz;
