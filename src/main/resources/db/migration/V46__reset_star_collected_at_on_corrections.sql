-- 종이별 보관함을 모두 0에서 시작한다. V45는 이전 교정을 옮긴 것으로 처리해 상자가 처음부터 차 있었다.
-- 별 상자는 앱 0.1.1에 처음 나와 아직 본 사용자가 없으므로, 옮긴 시각을 모두 지워 옮길 수 있는 별로 되돌린다.
update corrections set star_collected_at = null where star_collected_at is not null;
