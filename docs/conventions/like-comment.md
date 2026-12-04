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

- `diary_comments`: 200자. 기록·사용자를 지우면 cascade로 지워진다.
- 원댓글 - 답글 두 단계다. 답글(`parent_id`)은 원댓글에만 달 수 있고, 답글이나 자리만 남은 원댓글에는 달 수 없다(`COMMENT_REPLY_NOT_ALLOWED`). 이 기록에 없거나 볼 수 없는 원댓글이면 `COMMENT_NOT_FOUND`. 원댓글을 완전히 지우면 답글도 cascade로 지워진다.
- 볼 수 있는 기록(`DiaryVisibilityService`, 차단·내가 신고한 기록 제외)이면 누구나 단다. 나만 보기 기록에는 없다(`COMMENT_PRIVATE_DIARY`).
- 목록(`GET /diaries/{diaryId}/comments`)은 원댓글을 오래된 것이 위로 페이지 처리하고(커서는 마지막 원댓글 ID), 원댓글마다 `replies`(오래된 것이 위)를 붙인다. 서로 차단한 사람의 댓글, 숨겼거나 정지된 사람의 댓글(내 댓글은 보임), 내가 신고한 댓글은 뺀다. 빠지는 원댓글의 답글도 함께 빠진다. 응답의 `byDiaryAuthor`로 "작성자" 표시, `removable`로 삭제 메뉴를 정한다.
- 삭제·숨김·정지로 빠질 원댓글에 내가 볼 수 있는 답글이 있으면 `deleted: true` 자리로 남긴다(작성자 정보 null, 본문 빈 문자열). 서로 차단했거나 내가 신고한 원댓글은 답글이 있어도 뺀다.
- 삭제(`DELETE /comments/{commentId}`): 내 댓글이거나 내 기록에 달린 댓글만(`COMMENT_NOT_REMOVABLE`). 답글이 있는 원댓글은 `deleted_at`을 남기고 본문을 비운다. 그 밖에는 완전히 삭제하고, 자리만 남은 원댓글의 마지막 답글을 지우면 원댓글 자리도 지운다. 답글 달기와 원댓글 삭제가 엇갈리지 않도록 원댓글 행을 잠근다.
- 남의 댓글은 신고(`targetType = COMMENT`, 볼 수 있는 댓글만)·차단으로 처리한다. 저장 뒤 자동 검수하고, 걸리면 바로 숨기고(`hidden_at`) 신고함 "AI 자동 숨김"에 올린다. 운영자 숨김·되돌리기도 같은 컬럼을 쓴다.
- 댓글 수(`commentCount`)는 답글을 포함하고, 숨김·정지된 사람의 댓글과 자리만 남은 원댓글을 뺀 수로, 누가 봐도 같다(차단 관계는 세는 데 반영하지 않는다). 탐색 카드·공개 상세·내 기록 상세에 붙인다.
- 내 기록에 댓글이 달리면 작성자에게 푸시(`type=COMMENT`, `diaryId`, `commentId`)를 보낸다. 답글이면 원댓글 작성자에게 답글 푸시(`type=COMMENT_REPLY`, `diaryId`, `commentId`, `parentCommentId`)를 보내고, 기록 작성자가 원댓글 작성자이기도 하면 알림함에는 답글 알림 하나만 쌓는다. 자기 댓글은 알리지 않는다. 답글 푸시는 새 앱 버전 기기에만 보내고([push.md](push.md)), 그 경우 답글을 모르는 옛 앱 기기에는 예전처럼 댓글 푸시를 보낸다(댓글 설정을 따름). 원댓글 작성자가 이제 그 기록을 볼 수 없으면(그룹을 나감, 기록 작성자와 차단, 기록 신고) 답글 알림을 보내지 않는다. 숨김·정지로 내용만 가린 원댓글 자리도 기록 작성자는 지울 수 있다(`removable`). 그룹을 나가거나 내보내져도 남긴 댓글은 그대로다.
