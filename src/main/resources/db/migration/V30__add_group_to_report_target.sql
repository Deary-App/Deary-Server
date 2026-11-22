-- 그룹 신고: 그룹 이름·그룹 AI(이름·사진·말투)를 신고 대상으로 둔다. 신고 대상 사용자는 그룹장이다.
alter table reports drop constraint ck_reports_target_type;
alter table reports add constraint ck_reports_target_type check (target_type in ('DIARY', 'USER', 'CORRECTION', 'GROUP'));
