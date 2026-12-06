# 프로필

자기소개, 공개 프로필, 프로필의 기록 모아 보기를 바꿀 때 읽는다. 회원가입 정보 저장은 `ProfileService.handleProfileSave`를 본다.

## 자기소개

- `profiles.bio`: 한 줄, 50자 이하. 앞뒤 공백은 빼고, 비우거나 null이면 지운다. 50자 초과·줄바꿈은 `COMMON_INVALID_INPUT`(400)이다.
- 저장은 `PATCH /users/me/profile/bio`로 따로 한다. 옛 앱이 `PUT /users/me/profile`로 회원가입 정보를 저장해도 자기소개가 지워지지 않게 하기 위해서다. 두 저장 모두 프로필 `version`을 올린다.
- 바뀐 자기소개는 저장 뒤 AI 자동 검수를 한다. 걸리면 댓글처럼 바로 숨기고(`bio_hidden_at`) 신고함 "AI 자동 숨김"(`targetType = BIO`, `targetId` = 사용자 ID)에 올린다. 사용자가 직접 신고하는 대상은 아니다(프로필은 `USER`로 신고).
- 숨긴 자기소개는 다른 사람에게 null로 보이고, 본인에게는 내 프로필에서 그대로 보이며 `bioHidden`이 true다. 운영자의 숨김·되돌리기도 같은 컬럼을 쓴다. 자기소개를 바꾸면 숨김이 풀리고 다시 검수한다.

## 공개 프로필

- `GET /users/{userId}/profile`에 자기소개(`bio`)와 교정한 일기 수(`correctedDiaryCount`), 쪽지를 보낼 수 있는지(`messageSendStatus`, [message.md](message.md))를 붙인다.
- 교정한 일기 수는 그 사람이 교정한 서로 다른 일기 수다. 종이별을 옮겼는지와 상관없다. AI 교정(교정한 사람 없음)과 숨겨진 교정은 빼고, 지운 일기는 cascade로 빠진다.
- 종이별 보관함에 옮긴 별 수 `collectedStarCount`(상자 안 별)를 내 프로필·다른 사람 프로필 모두에 준다. 별은 교정 하나에 하나라 교정 건수로 센다.

## 종이별 보관함

- 사람 교정을 끝내면 별이 하나 쌓인다(`corrections.star_collected_at = null`). 교정한 일기 수에는 바로 들어가고, 상자 안 별에는 옮긴 뒤 들어간다.
- 내 프로필(`GET /users/{내 userId}/profile`)은 아직 옮기지 않은 별 수 `uncollectedStarCount`를 준다. 보관함 오른쪽 위 별 안의 숫자다. 다른 사람이 보면 null이고, 앱은 오른쪽 위 별을 그리지 않는다.
- 오른쪽 위 별을 누르면 `POST /users/me/collected-stars`로 가장 오래된, 옮기지 않은 교정 하나에 옮긴 시각을 남긴다. 응답의 `uncollectedStarCount`는 1 줄고 `collectedStarCount`는 1 는다. `correctedDiaryCount`는 바뀌지 않는다. 옮길 별이 없으면 바꾸지 않고 `collected = false`다.
- 동시에 여러 번 눌러도 행 잠금(`for update skip locked`)으로 서로 다른 별을 옮겨 남은 별보다 많이 옮겨지지 않는다. 별 하나 옮기기는 사용자 자기 숫자 사이의 이동이라, 응답을 못 받고 다시 보낸 요청은 별을 하나 더 옮길 수 있다.
- 숨겨진 교정은 옮기지 않은 별 수·옮긴 별 수·교정한 일기 수 모두에서 빠지고, 숨김을 되돌리면 숨기기 전 상태(옮김·안 옮김)로 돌아온다.
- 보관함은 모두 0에서 시작한다. V45가 이전 교정을 옮긴 것으로 처리했던 것을 V46에서 모두 옮기지 않은 별로 되돌렸다.

## 기록 모아 보기

- `GET /users/{userId}/public-diaries/monthly?year&month`: 그 달의 공개 기록을 날짜순으로 내려 이전기록탭과 같은 배열로 보여 준다. 볼 수 있는 조건과 카드 형식은 최신순 목록(`GET /users/{userId}/public-diaries`)과 같다. 옛 앱이 쓰는 최신순 목록은 그대로 둔다.
