-- 댓글 답글. 원댓글 - 답글 두 단계이고 답글은 원댓글에만 단다(parent_id가 있으면 답글).
-- 답글이 있는 원댓글을 지우면 자리만 남기도록 deleted_at을 기록하고 본문을 비운다. 원댓글을 완전히 지우면 답글도 함께 지운다.
alter table diary_comments add column parent_id bigint references diary_comments (id) on delete cascade;
alter table diary_comments add column deleted_at timestamptz;

create index idx_diary_comments_parent_id on diary_comments (parent_id, id);
