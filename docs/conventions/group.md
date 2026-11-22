# 그룹

그룹 만들기·관리, 그룹 코드 입장, 탈퇴 시 그룹 정리를 바꿀 때 읽는다.

## 구조

| 테이블 | 뜻 |
| --- | --- |
| `groups` | 이름(2~20자), 그룹 코드(`invite_code`, 8자리), 삭제 시각(soft delete) |
| `group_members` | 그룹·사용자·역할(`OWNER`/`MEMBER`). 들어온 시각은 `created_at`. (그룹, 사용자) unique |
| `group_bans` | 그룹장이 내보낸 사람. 같은 그룹에 다시 들어올 수 없다 |

## 규칙

- 만든 사람이 그룹장이다. 그룹장: 이름 바꾸기, 그룹 코드 다시 만들기, 멤버 내보내기, 그룹 삭제. 멤버: 친구 초대(그룹 코드 공유), 그룹 나가기. 그룹장은 나갈 수 없고 그룹을 삭제한다.
- 그룹은 사람당 10개(`group.max-groups-per-user`), 그룹당 30명(`group.max-members-per-group`, 그룹장 포함)이다. 사람당 수는 사용자 행을, 그룹 인원은 그룹 행을 `PESSIMISTIC_WRITE`로 잠그고 세서 동시에 들어와도 넘지 않는다.
- 그룹 코드: 그룹당 하나, 그룹을 만들 때 생긴다. 만료·사용 횟수는 없고, 그룹장이 다시 만들면 이전 코드는 바로 무효다. 8자리 대문자·숫자에서 헷갈리는 0·O·1·I·L을 뺀 31자로 `SecureRandom`이 만든다. 초대 링크는 `group.invite-url-base`(기본 `https://deary.app/g/`) + 코드다. 대소문자는 구분하지 않는다.
- 들어가기는 미리보기(`GET /group-invites/{code}`) → 들어가기(`POST /group-invites/{code}/join`)다. 둘 다 같은 조건을 확인한다: 없는 코드·삭제된 그룹(`GROUP_INVITE_NOT_FOUND`), 내보내진 사람(`GROUP_BANNED`), 이미 멤버(`GROUP_ALREADY_MEMBER`), 인원 초과(`GROUP_FULL`), 내 그룹 10개(`GROUP_LIMIT_EXCEEDED`). 앱이 없거나 가입 전이면 앱이 코드를 들고 있다가 가입 뒤 호출한다.
- 틀린 그룹 코드는 사람마다 10분에 10번까지 넣을 수 있고, 넘으면 `GROUP_TOO_MANY_INVITE_ATTEMPTS`(429)다. 서버 메모리에서 세므로 서버마다 따로 세고 재시작하면 초기화된다.
- 멤버가 아닌 사람에게는 그룹이 없는 것과 같이(`GROUP_NOT_FOUND`) 응답한다.
- 그룹 삭제는 soft delete이고 멤버 행은 지운다. 그룹 코드도 더 쓸 수 없다.
- 탈퇴: 그룹장이면 가장 먼저 들어온 멤버가 그룹장이 되고, 다른 멤버가 없으면 그룹을 삭제한다. 멤버 행은 사용자 삭제 때 cascade로 지워진다. 이 처리는 `WithdrawalService`에서 사용자 삭제 전에 한다.
- 그룹에 공개한 기록, 그룹 AI, 그룹 이름 자동 검수·신고는 그룹 공개 범위 기능(#104)에서 다룬다.
