# 쪽지

쪽지를 바꿀 때 읽는다. 화면은 Figma「② 쪽지 (12-03 확정)」(308~322)를 따른다.

## 보낼 수 있는 조건

- 교류가 있는 사람에게만 처음 쪽지를 보낸다. 교류는 셋 중 하나만 있으면 된다.
  - 사람 교정을 주고받음: 어느 쪽이든 상대 기록을 사람이 교정함(AI 교정 제외).
  - 서로 좋아요: 두 사람이 각각 상대 기록에 좋아요를 누름.
  - 답글로 이야기함: 한 사람의 댓글에 다른 사람이 답글을 닮.
- 상대가 나에게 보낸 쪽지가 있으면 교류와 상관없이 답장할 수 있고, 이어서 2통·3통도 보낼 수 있다.
- 처음 보낸 쪽지는 답장이 올 때까지 더 보낼 수 없다(`MESSAGE_WAITING_REPLY`).
- 하루(한국시간) 3통이다. 모든 상대에게 보낸 쪽지와 답장을 합쳐 센다(`MESSAGE_DAILY_LIMIT_EXCEEDED`).
- 300자 글자만 보내고, 보낸 쪽지는 고치거나 지울 수 없다.
- 서로 차단했거나 정지된 사람과는 주고받을 수 없다(`MESSAGE_USER_NOT_FOUND`). 쪽지함·대화에서도 빠진다.
- 판단은 `MessageEligibilityService`가 한다. 공개 프로필에서도 쓰므로 저장소(`MessageRepository`)만 본다. 결과는 `MessageSendStatus`(`SENDABLE`, `NO_INTERACTION`, `WAITING_REPLY`)이고, 공개 프로필의 `messageSendStatus`가 `SENDABLE`일 때만 쪽지 아이콘을 켠다(내 프로필은 null).

## 동시성

- 보내기는 보내는 사람의 사용자 행을 잠근 뒤(`findUserForUpdate`) 처음 1통·하루 3통을 확인하고 저장한다. 같은 사람이 동시에 보내도 하나씩 센다.

## API (`/users/me/messages`)

- 쪽지함 `GET /users/me/messages`: 상대마다 봉투 하나, 마지막 쪽지가 최신인 상대부터(커서는 마지막 쪽지 ID). `unreadCount`가 있으면 새 쪽지, 아니고 `lastSentByMe`면 답장 기다리는 중, 그 밖에는 날짜·`messageCount`를 보여 준다.
- 대화 `GET /users/me/messages/{userId}`: 그 상대와 주고받은 쪽지(최신순, 커서), `sendStatus`, 오늘 남은 수 `remainingCount`, 전체 수 `messageCount`. 주고받은 적이 없어도 조회할 수 있어 쪽지 쓰기 화면에도 쓴다.
- 보내기 `POST /users/me/messages/{userId}`: `{ content }`. 보낸 쪽지를 돌려준다.
- 읽음 `PATCH /users/me/messages/{userId}/read`: 봉투를 열면 그 상대에게 받은 쪽지를 모두 읽음으로 바꾼다.

## 신고·숨김

- 받은 쪽지만 신고할 수 있다(`targetType` `MESSAGE`, 신고 대상 사용자는 보낸 사람). 내가 신고한 쪽지는 쪽지함·대화에서 빠진다. 차단은 기존 사용자 차단을 쓴다.
- 운영자가 숨기면 `hidden_at`을 남기고 보낸 사람에게만 보인다. 되돌리면 다시 보인다.
- 두 사람만 보는 글이라 AI 자동 검수는 하지 않는다.

## 알림

- 쪽지가 오면 알림함에 `MESSAGE`(actor가 보낸 사람, `message_id`)를 쌓고, 알림 설정의 쪽지(`message`)를 켜 둔 사람에게 푸시한다. 푸시에는 내용을 넣지 않고(「○○님의 쪽지가 도착했어요 / Deary에서 열어 보세요」), 새 종류 알림이라 기준 앱 버전 이상 기기에만 보낸다([push.md](push.md)). 숨긴 쪽지의 알림은 알림함에서 빠진다.
- 탈퇴하면 주고받은 쪽지와 그 알림을 cascade로 지운다.
