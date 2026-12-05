# 그룹

그룹 만들기·관리, 그룹 코드 입장, 탈퇴 시 그룹 정리를 바꿀 때 읽는다.

## 구조

| 테이블 | 뜻 |
| --- | --- |
| `groups` | 이름(2~20자), 그룹 코드(`invite_code`, 8자리), 삭제 시각(soft delete) |
| `group_members` | 그룹·사용자·역할(`OWNER`/`MEMBER`), 새 기록 알림 수신(`diary_notification`, 기본 켜짐). 들어온 시각은 `created_at`. (그룹, 사용자) unique |
| `group_bans` | 그룹장이 내보낸 사람. 같은 그룹에 다시 들어올 수 없다 |

## 규칙

- 만든 사람이 그룹장이다. 그룹장: 이름 바꾸기, 그룹 코드 다시 만들기, 멤버 내보내기, 그룹 삭제. 멤버: 친구 초대(그룹 코드 공유), 그룹 나가기. 그룹장은 나갈 수 없고 그룹을 삭제한다.
- 그룹은 사람당 10개(`group.max-groups-per-user`), 그룹당 30명(`group.max-members-per-group`, 그룹장 포함)이다. 사람당 수는 사용자 행을, 그룹 인원은 그룹 행을 `PESSIMISTIC_WRITE`로 잠그고 세서 동시에 들어와도 넘지 않는다.
- 그룹 코드: 그룹당 하나, 그룹을 만들 때 생긴다. 만료·사용 횟수는 없고, 그룹장이 다시 만들면 이전 코드는 바로 무효다. 8자리 대문자·숫자에서 헷갈리는 0·O·1·I·L을 뺀 31자로 `SecureRandom`이 만든다. 초대 링크는 `group.invite-url-base`(기본 `https://deary-server.onpod.ai/g/`) + 코드다. 대소문자는 구분하지 않는다.
- 초대 링크 열기: 서버가 iOS 앱 연결 파일(`GET /.well-known/apple-app-site-association`, `/g/*`를 `group.ios-app-id` 앱에 연결)과 초대 안내 페이지(`GET /g/{code}`)를 인증 없이 내려준다(`GroupInviteLinkController`, Swagger 제외). 앱이 있으면 iOS가 링크를 앱으로 열고, 브라우저에서 열리면 안내 페이지가 코드와 "앱에서 열기"(`{group.app-scheme}://g/{code}`, 카카오톡 같은 앱 안 브라우저용)·App Store 버튼을 보여 준다. 페이지는 그룹을 조회하지 않고 형식(`[A-Z0-9]{4,16}`)만 확인한다. 클라 `app.json`의 Team ID·번들 ID·스킴이나 App Store 앱 ID가 바뀌면 `group.ios-app-id`·`app-scheme`·`app-store-id`도 함께 바꾼다.
- 들어가기는 미리보기(`GET /group-invites/{code}`) → 들어가기(`POST /group-invites/{code}/join`)다. 둘 다 같은 조건을 확인한다: 없는 코드·삭제된 그룹(`GROUP_INVITE_NOT_FOUND`), 내보내진 사람(`GROUP_BANNED`), 이미 멤버(`GROUP_ALREADY_MEMBER`), 인원 초과(`GROUP_FULL`), 내 그룹 10개(`GROUP_LIMIT_EXCEEDED`). 앱이 없거나 가입 전이면 앱이 코드를 들고 있다가 가입 뒤 호출한다.
- 틀린 그룹 코드는 사람마다 10분에 10번까지 넣을 수 있고, 넘으면 `GROUP_TOO_MANY_INVITE_ATTEMPTS`(429)다. 서버 메모리에서 세므로 서버마다 따로 세고 재시작하면 초기화된다.
- 멤버가 아닌 사람에게는 그룹이 없는 것과 같이(`GROUP_NOT_FOUND`) 응답한다.
- 그룹 삭제는 soft delete이고 멤버 행은 지운다. 그룹 코드도 더 쓸 수 없다.
- 탈퇴: 그룹장이면 가장 먼저 들어온 멤버가 그룹장이 되고, 다른 멤버가 없으면 그룹을 삭제한다. 멤버 행은 사용자 삭제 때 cascade로 지워진다. 이 처리는 `WithdrawalService`에서 사용자 삭제 전에 한다.
- 그룹 공개: 기록은 전체 공개와 그룹 여러 개(`diary_groups`)에 함께 공개할 수 있다. 그 그룹 멤버가 기록을 보고 언어와 상관없이 교정한다. 탐색 그룹 탭은 `GET /groups/{groupId}/diaries`(멤버만, 언어 필터 없음)다. 공개할 그룹은 내가 멤버인 그룹이어야 한다(`GROUP_NOT_FOUND`).
- 나가기·내보내기: 그 사람이 이 그룹에 공개한 기록에서 그룹 공개를 빼고(남은 범위가 없으면 나만 보기), 그 사람이 맡고 있던 교정 중 더 볼 수 없게 된 것을 푼다. 삭제: 이 그룹에 공개한 모든 기록에서 그룹 공개를 빼고 멤버들의 맡은 교정을 같은 방식으로 정리한다. 나만 보기가 돼도 하루 횟수를 쓰는 AI 교정은 자동으로 하지 않는다. 남긴 댓글·좋아요는 그대로다. `GroupMemberLeftEvent`·`GroupDeletedEvent`를 같은 트랜잭션의 `DiaryGroupListener`가 처리한다.
- 새 기록 알림: 그룹에 공개한 기록을 새로 쓰면(`DiaryCreatedEvent`) 그 기록이 공개된 그룹들의 멤버에게 알린다. 작성자 본인, 작성자와 서로 차단한 사람, 정지된 사람은 빼고, 여러 그룹에 함께 있어도 한 사람에게 1건이다(알림을 켜 둔 그룹, 그중 먼저 들어간 그룹으로 알린다). 자동 검수 결과와 상관없이 바로 보내고, 나중에 공개 범위를 바꿔 그룹을 더해도 보내지 않는다. 모두 알림함(`GROUP_DIARY`)에 쌓고, 푸시는 멤버가 그 그룹 알림을 켜 두고(`PUT /groups/{groupId}/notification-setting`, 멤버마다 따로, 다시 들어오면 켜짐) 알림 설정의 그룹 새 기록 전체 설정(`groupDiary`, [push.md](push.md))도 켜 둔 경우에만 보낸다. 그룹 정보·내 그룹 목록의 `diaryNotification`이 내 설정이다.
- 그룹 AI: 그룹마다 AI 프로필(이름·사진·말투, `ai_profiles.group_id`, 사진은 그룹 폴더 `groups/{groupId}/`에 두어 그룹장이 바뀌거나 탈퇴해도 남는다)과 기다리는 시간(`groups.ai_waiting_time`, 기본 1일)이 있고 그룹장만 바꾼다(`PUT /groups/{groupId}/ai-profile`). 그룹 하나에만 공개한 기록의 AI 교정은 그룹 AI가 하고(`corrections.ai_group_id`) 멤버 모두에게 그룹 AI로 보인다. 그룹에 공개한 기록의 AI 교정 예약은 작성자의 AI 교정이 켜져 있을 때 그룹들의 기다리는 시간 중 가장 짧은 시간(전체 공개도 함께면 내 시간과 비교해 짧은 쪽)이다.
- 자동 검수·신고: 그룹 이름과 그룹 AI(이름·말투·사진)는 만들기·이름 바꾸기·그룹 AI 저장 뒤 자동 검수하고, 걸리면 숨기지 않고 신고함 대기(`PENDING`)에 올린다. 멤버는 그룹을 신고할 수 있다(`targetType = GROUP`, 대상 사용자는 그룹장). 운영자의 숨김 처리는 그룹 AI를 기본값으로 되돌리고 과거 그룹 AI 교정의 그 이름은 Deary로 바꾸고 그 사진은 내리며, 되돌리기(REOPEN)로 복구되지 않는다. 그룹 AI 교정은 교정한 시점의 그룹 AI 이름·사진으로 보인다.
