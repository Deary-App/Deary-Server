package com.deary.server.domain.like.repository;

import com.deary.server.domain.like.entity.DiaryLike;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiaryLikeRepository extends JpaRepository<DiaryLike, Long> {

	/**
	 * 이미 눌렀으면 아무 일도 하지 않는다. 같은 사람이 동시에 눌러도 한 번만 저장된다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			insert into diary_likes (diary_id, user_id, created_at, updated_at)
			values (:diaryId, :userId, now(), now())
			on conflict (diary_id, user_id) do nothing
			""", nativeQuery = true)
	int saveDiaryLikeIfAbsent(@Param("diaryId") Long diaryId, @Param("userId") Long userId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from DiaryLike l where l.diary.id = :diaryId and l.user.id = :userId")
	int deleteDiaryLike(@Param("diaryId") Long diaryId, @Param("userId") Long userId);

	long countDiaryLikeByDiaryId(Long diaryId);

	boolean existsDiaryLikeByDiaryIdAndUserId(Long diaryId, Long userId);

	@Query("""
			select l.diary.id as diaryId, count(l) as likeCount from DiaryLike l
			where l.diary.id in :diaryIds
			group by l.diary.id
			""")
	List<DiaryLikeCount> countAllDiaryLikeByDiaryIdIn(@Param("diaryIds") Collection<Long> diaryIds);

	@Query("select l.diary.id from DiaryLike l where l.user.id = :userId and l.diary.id in :diaryIds")
	List<Long> findAllLikedDiaryId(@Param("userId") Long userId, @Param("diaryIds") Collection<Long> diaryIds);

	/**
	 * 좋아요 누른 사람(최근 먼저). 서로 차단한 사람은 목록에서 뺀다(수에는 포함).
	 */
	@Query("""
			select l from DiaryLike l
			join fetch l.user u
			where l.diary.id = :diaryId
			and (:cursor is null or l.id < :cursor)
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :viewerId and b.blocked.id = u.id)
				or (b.blocker.id = u.id and b.blocked.id = :viewerId)
			)
			order by l.id desc
			""")
	List<DiaryLike> findAllDiaryLikeByDiaryId(@Param("viewerId") Long viewerId, @Param("diaryId") Long diaryId,
			@Param("cursor") Long cursor, Limit limit);

	interface DiaryLikeCount {

		Long getDiaryId();

		long getLikeCount();

	}

}
