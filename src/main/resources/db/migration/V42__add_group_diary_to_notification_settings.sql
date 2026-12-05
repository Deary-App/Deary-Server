-- 그룹 새 기록 푸시를 한 번에 켜고 끄는 전체 설정. 켜져 있고 그 그룹 알림(group_members.diary_notification)도 켜져 있을 때만 푸시한다.
-- 꺼도 알림함에는 쌓는다.
alter table notification_settings add column group_diary boolean not null default true;
