package com.deary.server.domain.comment.repository;

import com.deary.server.domain.comment.entity.DiaryComment;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiaryCommentRepository extends JpaRepository<DiaryComment, Long> {

	/**
	 * 원댓글 한 페이지. 오래된 것이 위. 서로 차단한 사람·내가 신고한 원댓글은 답글까지 뺀다.
	 * 삭제·숨김·정지된 사람의 원댓글(내 댓글 제외)은 내가 볼 수 있는 답글이 있을 때만 자리로 남긴다.
	 */
	@Query("""
			select c from DiaryComment c
			join fetch c.user u
			where c.diary.id = :diaryId
			and c.parent is null
			and (:cursor is null or c.id > :cursor)
			and (
				(c.deletedAt is null and (u.id = :viewerId or (c.hiddenAt is null and u.suspendedAt is null)))
				or exists (
					select r.id from DiaryComment r
					join r.user ru
					where r.parent.id = c.id
					and (ru.id = :viewerId or (r.hiddenAt is null and ru.suspendedAt is null))
					and not exists (
						select b.id from UserBlock b
						where (b.blocker.id = :viewerId and b.blocked.id = ru.id)
						or (b.blocker.id = ru.id and b.blocked.id = :viewerId)
					)
					and not exists (
						select rp.id from Report rp
						where rp.reporter.id = :viewerId
						and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.COMMENT
						and rp.targetId = r.id
					)
				)
			)
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :viewerId and b.blocked.id = u.id)
				or (b.blocker.id = u.id and b.blocked.id = :viewerId)
			)
			and not exists (
				select rp.id from Report rp
				where rp.reporter.id = :viewerId
				and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.COMMENT
				and rp.targetId = c.id
			)
			order by c.id
			""")
	List<DiaryComment> findAllRootDiaryComment(@Param("viewerId") Long viewerId, @Param("diaryId") Long diaryId,
			@Param("cursor") Long cursor, Limit limit);

	/**
	 * 원댓글들의 답글. 오래된 것이 위. 서로 차단한 사람의 답글, 숨김·정지된 사람의 답글(내 답글 제외), 내가 신고한 답글은 뺀다.
	 */
	@Query("""
			select c from DiaryComment c
			join fetch c.user u
			where c.parent.id in :parentIds
			and (u.id = :viewerId or (c.hiddenAt is null and u.suspendedAt is null))
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :viewerId and b.blocked.id = u.id)
				or (b.blocker.id = u.id and b.blocked.id = :viewerId)
			)
			and not exists (
				select rp.id from Report rp
				where rp.reporter.id = :viewerId
				and rp.targetType = com.deary.server.domain.report.entity.ReportTargetType.COMMENT
				and rp.targetId = c.id
			)
			order by c.id
			""")
	List<DiaryComment> findAllReplyDiaryComment(@Param("viewerId") Long viewerId,
			@Param("parentIds") Collection<Long> parentIds);

	/**
	 * 답글을 달거나 원댓글을 지울 때 같은 원댓글을 두고 엇갈리지 않도록 잠근다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from DiaryComment c where c.id = :commentId")
	Optional<DiaryComment> findDiaryCommentForUpdate(@Param("commentId") Long commentId);

	boolean existsDiaryCommentByParentId(Long parentId);

	/**
	 * 목록·상세에 붙이는 댓글 수(답글 포함). 숨김·정지된 사람의 댓글과 삭제 자리만 남은 원댓글은 세지 않는다(누가 봐도 같은 숫자).
	 */
	@Query("""
			select c.diary.id as diaryId, count(c) as commentCount from DiaryComment c
			where c.diary.id in :diaryIds and c.hiddenAt is null and c.deletedAt is null and c.user.suspendedAt is null
			group by c.diary.id
			""")
	List<DiaryCommentCount> countAllDiaryCommentByDiaryIdIn(@Param("diaryIds") Collection<Long> diaryIds);

	interface DiaryCommentCount {

		Long getDiaryId();

		long getCommentCount();

	}

}
