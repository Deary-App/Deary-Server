package com.deary.server.domain.comment.repository;

import com.deary.server.domain.comment.entity.DiaryComment;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiaryCommentRepository extends JpaRepository<DiaryComment, Long> {

	/**
	 * 오래된 댓글이 위. 서로 차단한 사람의 댓글, 숨김·정지된 사람의 댓글(내 댓글 제외), 내가 신고한 댓글은 뺀다.
	 */
	@Query("""
			select c from DiaryComment c
			join fetch c.user u
			where c.diary.id = :diaryId
			and (:cursor is null or c.id > :cursor)
			and (u.id = :viewerId or (c.hiddenAt is null and u.suspendedAt is null))
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :viewerId and b.blocked.id = u.id)
				or (b.blocker.id = u.id and b.blocked.id = :viewerId)
			)
			and not exists (
				select r.id from Report r
				where r.reporter.id = :viewerId
				and r.targetType = com.deary.server.domain.report.entity.ReportTargetType.COMMENT
				and r.targetId = c.id
			)
			order by c.id
			""")
	List<DiaryComment> findAllDiaryComment(@Param("viewerId") Long viewerId, @Param("diaryId") Long diaryId,
			@Param("cursor") Long cursor, Limit limit);

	/**
	 * 목록·상세에 붙이는 댓글 수. 숨김·정지된 사람의 댓글은 세지 않는다(누가 봐도 같은 숫자).
	 */
	@Query("""
			select c.diary.id as diaryId, count(c) as commentCount from DiaryComment c
			where c.diary.id in :diaryIds and c.hiddenAt is null and c.user.suspendedAt is null
			group by c.diary.id
			""")
	List<DiaryCommentCount> countAllDiaryCommentByDiaryIdIn(@Param("diaryIds") Collection<Long> diaryIds);

	interface DiaryCommentCount {

		Long getDiaryId();

		long getCommentCount();

	}

}
