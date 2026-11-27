-- 운영자가 보내는 광고성 푸시(이벤트·혜택·새 기능 홍보)를 위한 [선택] 광고성 정보 알림 수신 동의를 추가한다.
-- MARKETING 자리는 v2부터 앱 이용 기록 수집 동의로 쓰므로 새 종류(ADVERTISING)로 둔다.
-- 광고성 푸시는 이 약관의 현재 버전에 최신 동의가 '동의'인 회원에게만, 한국 시간 8시~21시에만 보낸다.
alter table terms drop constraint ck_terms_type;
alter table terms add constraint ck_terms_type
    check (type in ('SERVICE', 'PRIVACY', 'AGE_OVER_14', 'AI_CORRECTION', 'MARKETING', 'ADVERTISING'));

insert into terms (type, version, title, content, required, created_at, updated_at) values
('ADVERTISING', 'v1', '광고성 정보 알림 수신 동의', $$[선택]
Deary 운영팀(이하 "운영자")이 이벤트, 혜택, 새 기능 소개 같은 광고성 정보를 앱 푸시 알림으로 보내는 것에 동의합니다.

1. 보내는 내용: 이벤트·프로모션, 혜택, 새 기능과 서비스 소식
2. 보내는 방법: 앱 푸시 알림. 알림 제목 앞에 "(광고)"를 표시합니다.
3. 보내는 시간: 한국 시간 오전 8시부터 오후 9시 사이에만 보냅니다.
4. 동의하지 않아도 서비스를 이용할 수 있습니다. 교정 도착·댓글 같은 서비스 알림과 운영 공지는 동의와 관계없이 받습니다.
5. 설정 > 약관 및 동의 관리에서 언제든지 동의를 철회할 수 있습니다.$$, false, now(), now());
