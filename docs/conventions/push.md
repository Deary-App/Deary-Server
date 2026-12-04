# 푸시 알림

푸시 알림 종류·문구, 운영자 푸시, 광고성 알림을 바꿀 때 읽는다. 기기 토큰 등록·삭제와 로그아웃 정리는 [auth.md](auth.md)를 본다.

## 서비스 알림

- 교정 도착(`CORRECTION`), 고마워요(`CORRECTION_REACTION`), 댓글(`COMMENT`), AI 교정 실패(`AI_CORRECTION_FAILED`), AI 교정 안내(`AI_NUDGE`)는 이벤트가 생기면 `PushNotificationListener`가 커밋 뒤 따로 보낸다. 문구는 `PushMessage`에 ko·ja·en으로 두고 기기 언어(`push_tokens.language`)로 고른다.
- 모든 푸시는 `ExpoPushClient`로 보내고, Expo가 '등록되지 않은 기기'로 알려 준 토큰은 바로 지우며 접수표(`push_tickets`)는 `PushReceiptScheduler`가 나중에 확인한다.

## 운영자 푸시

- 운영자는 `/api/v1/admin/push-notifications`(운영자 페이지 `/admin/index.html#/push`)로 직접 보낸다. 인증은 다른 운영자 API처럼 `X-Admin-Key`다.
- 발송마다 정한다.
  - 받을 사람(`targetType`): `ALL`(토큰이 있는 모두), `USERS`(`userIds`, 1000명까지), `GROUP`(`groupId`의 멤버, 삭제된 그룹이면 없음)
  - 언어별 문구(`messages`): ko·ja·en 중 쓴 언어의 기기에만 보낸다. 다른 언어로 대신 보내지 않는다.
  - 광고 여부(`advertising`), 눌렀을 때 열 링크(`link`, `https://` 또는 `deary…://`. 비우면 앱만 연다)
- 대상 조건과 관계없이 정지된 사용자(`users.suspended_at`)와 제외 목록(`admin_push_exclusions`)의 사용자는 빠진다. 제외 목록은 누가 제외됐는지 드러나지 않도록 웹·API를 두지 않고 Supabase SQL 편집기에서 `admin_push_exclusions`에 직접 넣고 지운다(`user_id` unique). 서비스 알림에는 영향이 없다.
- `POST /push-notifications/preview`로 받을 사람·기기 수와 실제로 보낼 문구를 먼저 확인한다. 저장하거나 보내지 않는다.
- `POST /push-notifications`는 `admin_push_notifications`에 한 행(`SENDING`)을 남기고 바로 응답한 뒤, 커밋 뒤 `AdminPushNotificationListener`가 Expo에 100건씩 나눠 보낸다. 한 묶음이 실패해도 나머지는 보내고, 끝나면 받을 사람·기기·접수·만료·실패 수와 함께 `SENT`로, 예상하지 못한 오류면 `FAILED`로 바꾼다. 대상은 보내는 시점에 다시 계산한다.
- 운영자 화면은 작성할 때마다 `requestKey`(UUID)를 만들고, 같은 키로 다시 보내면 새로 보내지 않고 처음 기록을 돌려준다(unique 제약).
- 알림 data는 `type=ANNOUNCEMENT`, `notificationId`, `link`(있을 때)다. 앱은 `link`가 있으면 그 링크를, 없으면 앱만 연다.

## 광고성 알림

- 광고성 운영자 푸시는 [선택] 광고성 정보 알림 수신 동의(`TermsType.ADVERTISING`)의 현재 버전에 최신 동의가 '동의'인 사람에게만 보낸다. 동의·철회는 기존 약관 동의 API(`POST /users/me/consents`)로 저장한다. `MARKETING`은 앱 이용 기록 수집 동의라 쓰지 않는다.
- 한국 시간 8시~21시에만 보낼 수 있다. 그 밖의 시간에는 미리보기·발송 모두 `PUSH_ADMIN_ADVERTISING_NIGHT`(400)이고, 접수 뒤 보내기 전에 밤이 되면 아무에게도 보내지 않는다. 야간 광고 수신 동의는 따로 받지 않는다.
- 제목 앞에 `(광고)`(ja `(広告)`, en `(Ad)`)를, 본문 끝에 수신 거부 방법(설정 > 약관 및 동의 관리)을 서버가 붙인다. 기록에는 운영자가 입력한 문구를 그대로 저장한다.
