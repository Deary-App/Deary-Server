# 푸시 알림

푸시 알림 종류·문구, 운영자 푸시, 광고성 알림을 바꿀 때 읽는다. 기기 토큰 등록·삭제와 로그아웃 정리는 [auth.md](auth.md)를 본다.

## 서비스 알림

- 교정 도착(`CORRECTION`), 고마워요(`CORRECTION_REACTION`), 댓글(`COMMENT`), 답글(`COMMENT_REPLY`, `diaryId`·`commentId`(답글)·`parentCommentId`), 그룹 새 기록(`GROUP_DIARY`, `diaryId`·`groupId`, 여러 사람에게 100건씩 나눠 보냄), 쪽지(`MESSAGE`, `senderId`·`messageId`, 내용 없이 「○○님의 쪽지가 도착했어요」), AI 교정 실패(`AI_CORRECTION_FAILED`), AI 교정 안내(`AI_NUDGE`)는 이벤트가 생기면 `PushNotificationListener`가 커밋 뒤 따로 보낸다. 문구는 `PushMessage`에 ko·ja·en으로 두고 기기 언어(`push_tokens.language`)로 고른다. 화면설계서(Figma 305)를 따라 댓글·답글은 제목에 상대 이름(「○○님이 댓글을 달았어요」), 본문에 댓글 내용을 넣고, 그룹 새 기록은 제목에 그룹 이름, 본문에 「○○님이 새 기록을 썼어요」를 넣는다. 닉네임이 없으면 이름 없는 문구를 쓴다.
- 서비스 알림은 모두 보내기 전에 받는 사람의 알림함(`notifications`)에 먼저 쌓는다. 알림함 저장이 실패해도 푸시는 보내지만, 알림 설정을 확인하지 못하면 보내지 않는다. AI 교정 실패·AI 교정 안내는 끌 수 없다.
- 기존 푸시의 `type`과 data는 옛 앱 호환을 위해 바꾸지 않는다.
- 모든 푸시는 `ExpoPushClient`로 보내고, Expo가 '등록되지 않은 기기'로 알려 준 토큰은 바로 지우며 접수표(`push_tickets`)는 `PushReceiptScheduler`가 나중에 확인한다.

## 알림함과 알림 설정

- 알림함(`notifications`)에는 문구를 저장하지 않고 종류(`CORRECTION`, `CORRECTION_REACTION`, `COMMENT`, `COMMENT_REPLY`, `GROUP_DIARY`, `AI_CORRECTION_FAILED`, `AI_NUDGE`, `ANNOUNCEMENT`, `MESSAGE`)와 대상 ID(`actor_id`, `diary_id`, `comment_id`, `correction_id`, `group_id`, `message_id`, `admin_push_notification_id`)만 남긴다. 관련 사용자·기록·댓글·교정·그룹·쪽지·운영자 발송 기록이 지워지면 cascade로 함께 지운다. 9시 알림(앱 로컬)만 쌓지 않는다.
- 운영자 공지·광고는 보내기 전에 받는 사람마다 알림함에 쌓고, 받은 기기 언어(`language`, 기기가 여러 대면 가장 나중에 등록한 기기)를 남긴다. 조회할 때 그 언어의 제목·본문·링크를 푸시와 같게(광고면 `(광고)`와 수신 거부 방법) 붙인다.
- 조회(`GET /users/me/notifications`, 최신순, 커서)할 때 상대 닉네임·사진과 AI 교정의 지금 AI 이름을 붙인다. 서로 차단한 사람이 일으킨 알림과 숨겨졌거나 자리만 남은 댓글의 알림은 목록과 안 읽은 수(`GET /users/me/notifications/unread-count`)에서 함께 뺀다.
- 읽음은 하나씩(`PATCH /users/me/notifications/{id}/read`, 멱등) 또는 모두(`PATCH /users/me/notifications/read-all`) 바꾼다.
- 90일(`notification.retention-days`)이 지난 알림은 `NotificationCleanupScheduler`가 매일 새벽 4시(한국시간)에 지운다.
- 알림 설정(`notification_settings`, `GET`/`PUT /users/me/notification-settings`)은 교정(고마워요 포함)·댓글·답글·그룹 새 기록(`groupDiary`, 전체)·쪽지(`message`) 푸시를 켜고 끈다. 행이 없으면 모두 켜진 것이다. 꺼도 알림함에는 쌓고 푸시만 보내지 않는다. 그룹 새 기록은 이 전체 설정과 그룹마다 정한 설정(`PUT /groups/{groupId}/notification-setting`, [group.md](group.md))이 모두 켜져 있어야 푸시한다. 9시 알림은 앱 로컬 알림이라 서버가 관리하지 않는다.
- 앱은 푸시 토큰을 등록할 때 앱 버전(`push_tokens.app_version`, 선택)을 보낸다. 앱보다 서버를 먼저 배포하므로 새 종류 알림(답글·그룹 새 기록·쪽지)의 푸시는 기준 버전(`push.new-type-min-app-version`, `PUSH_NEW_TYPE_MIN_APP_VERSION`, 예: 1.5.0) 이상인 기기에만 보낸다. 기준을 비우면 새 종류 푸시는 보내지 않고 알림함에만 쌓는다. 옛 앱은 버전을 보내지 않아 비어 있어 받지 않는다.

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
