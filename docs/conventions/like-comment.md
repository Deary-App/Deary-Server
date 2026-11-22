# 좋아요·댓글

기록 좋아요와 댓글을 바꿀 때 읽는다.

## 좋아요

- `diary_likes`: (기록, 사용자) unique. 기록·사용자를 지우면 cascade로 지워진다.
- 볼 수 있는 기록(`DiaryVisibilityService`, 차단·내가 신고한 기록 제외)에만 누를 수 있고, 나만 보기 기록에는 없다(`LIKE_PRIVATE_DIARY`).
- 누르기 `PUT /diaries/{diaryId}/likes/me`, 취소 `DELETE /diaries/{diaryId}/likes/me`. 둘 다 멱등이고, 누르기는 `insert ... on conflict do nothing`으로 동시에 눌러도 한 번만 저장한다. 응답은 `{ likedByMe, likeCount }`.
- 좋아요 수는 차단한 사람 것도 포함해 누가 봐도 같은 숫자다. 탐색 카드·공개 상세에 `likeCount`·`likedByMe`, 내 기록 상세에 `likeCount`를 붙인다.
- 누가 눌렀는지(`GET /diaries/{diaryId}/likes`, 최근 순, 커서)는 작성자만 본다(`LIKE_AUTHOR_ONLY`). 서로 차단한 사람은 목록에서 빠진다.
- 좋아요는 알림을 보내지 않는다. 그룹을 나가거나 내보내져도 남긴 좋아요는 그대로다.
