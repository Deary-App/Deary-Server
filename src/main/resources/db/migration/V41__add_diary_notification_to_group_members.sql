-- 그룹 새 기록 알림을 그룹마다 켜고 끈다. 꺼도 알림함에는 쌓고 푸시만 보내지 않는다. 다시 들어오면 켜진 상태로 시작한다.
alter table group_members add column diary_notification boolean not null default true;
