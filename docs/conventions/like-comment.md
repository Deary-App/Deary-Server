# 좋아요·댓글

기록 좋아요와 댓글을 바꿀 때 읽는다.

## 좋아요

- `diary_likes`: (기록, 사용자) unique. 기록·사용자를 지우면 cascade로 지워진다.
- 볼 수 있는 기록(`DiaryVisibilityService`, 차단·내가 신고한 기록 제외)에만 누를 수 있고, 나만 보기 기록에는 없다(`LIKE_PRIVATE_DIARY`).
- 누르기 `PUT /diaries/{diaryId}/likes/me`, 취소 `DELETE /diaries/{diaryId}/likes/me`. 둘 다 멱등이고, 누르기는 `insert ... on conflict do nothing`으로 동시에 눌러도 한 번만 저장한다. 응답은 `{ likedByMe, likeCount }`.
- 좋아요 수는 차단한 사람 것도 포함해 누가 봐도 같은 숫자다. 탐색 카드·공개 상세에 `likeCount`·`likedByMe`, 내 기록 상세에 `likeCount`를 붙인다.
- 누가 눌렀는지(`GET /diaries/{diaryId}/likes`, 최근 순, 커서)는 작성자만 본다(`LIKE_AUTHOR_ONLY`). 서로 차단한 사람은 목록에서 빠진다.
- 좋아요는 알림을 보내지 않는다. 그룹을 나가거나 내보내져도 남긴 좋아요는 그대로다.

## 댓글

- `diary_comments`: 200자, 답글 없음. 기록·사용자를 지우면 cascade로 지워진다.
- 볼 수 있는 기록(`DiaryVisibilityService`, 차단·내가 신고한 기록 제외)이면 누구나 단다. 나만 보기 기록에는 없다(`COMMENT_PRIVATE_DIARY`).
- 목록(`GET /diaries/{diaryId}/comments`)은 오래된 것이 위(커서는 마지막 댓글 ID). 서로 차단한 사람의 댓글, 숨겼거나 정지된 사람의 댓글(내 댓글은 보임), 내가 신고한 댓글은 뺀다. 응답의 `byDiaryAuthor`로 "작성자" 표시, `removable`로 삭제 메뉴를 정한다.
- 삭제(`DELETE /comments/{commentId}`): 내 댓글이거나 내 기록에 달린 댓글만(`COMMENT_NOT_REMOVABLE`). 완전히 삭제한다.
- 남의 댓글은 신고(`targetType = COMMENT`, 볼 수 있는 댓글만)·차단으로 처리한다. 저장 뒤 자동 검수하고, 걸리면 바로 숨기고(`hidden_at`) 신고함 "AI 자동 숨김"에 올린다. 운영자 숨김·되돌리기도 같은 컬럼을 쓴다.
- 댓글 수(`commentCount`)는 숨김·정지된 사람의 댓글을 뺀 수로, 누가 봐도 같다(차단 관계는 세는 데 반영하지 않는다). 탐색 카드·공개 상세·내 기록 상세에 붙인다.
- 내 기록에 댓글이 달리면 작성자에게 푸시(`type=COMMENT`, `diaryId`, `commentId`)를 보낸다. 자기 댓글은 알리지 않는다. 그룹을 나가거나 내보내져도 남긴 댓글은 그대로다.
