package com.deary.server.domain.correction.repository;

import com.deary.server.domain.correction.entity.Correction;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CorrectionRepository extends JpaRepository<Correction, Long> {

	Optional<Correction> findCorrectionByRequestDiaryId(Long diaryId);

	@Query("""
			select distinct c from Correction c
			left join fetch c.corrector
			left join fetch c.items i
			left join fetch i.sentence
			where c.request.diary.id = :diaryId
			""")
	Optional<Correction> findCorrectionWithItemsByDiaryId(@Param("diaryId") Long diaryId);

	// Correction.getCorrectorId() 때문에 이름으로 만든 쿼리가 corrector.id로 풀리지 않아 직접 쓴다.
	@Query("""
			select count(c) > 0 from Correction c
			where c.request.diary.id = :diaryId and c.corrector.id = :correctorId
			""")
	boolean existsCorrectionByRequestDiaryIdAndCorrectorId(@Param("diaryId") Long diaryId,
			@Param("correctorId") Long correctorId);

	@Query("""
			select count(c) > 0 from Correction c
			left join c.corrector corrector
			where c.request.diary.user.id = :userId and c.readAt is null
			and c.hiddenAt is null and (corrector is null or corrector.suspendedAt is null)
			""")
	boolean existsUnreadCorrectionByDiaryUserId(@Param("userId") Long userId);

	@Query("""
			select c from Correction c
			join fetch c.request r
			join fetch r.diary d
			where c.corrector.id = :correctorId
			and (:cursor is null or c.id < :cursor)
			order by c.id desc
			""")
	List<Correction> findAllCorrectionByCorrectorId(@Param("correctorId") Long correctorId,
			@Param("cursor") Long cursor, Limit limit);

	@Query("""
			select c.request.diary.id as diaryId, c.readAt as readAt from Correction c
			left join c.corrector corrector
			where c.request.diary.id in :diaryIds
			and c.hiddenAt is null and (corrector is null or corrector.suspendedAt is null)
			""")
	List<CorrectionReadState> findAllCorrectionReadStateByDiaryIdIn(@Param("diaryIds") Collection<Long> diaryIds);

	@Modifying(flushAutomatically = true)
	@Query("update Correction c set c.aiImagePath = null where c.ai = true and c.aiImagePath = :aiImagePath")
	int updateAllCorrectionAiImagePathNullByAiImagePath(@Param("aiImagePath") String aiImagePath);

	// 그룹 AI 교정이 아닌, 이 사용자 기록의 AI 교정 중 이름이 aiName인 것
	@Modifying(flushAutomatically = true)
	@Query("""
			update Correction c set c.aiName = :newAiName
			where c.ai = true and c.aiGroupId is null and c.aiName = :aiName
			and c.request.id in (select r.id from CorrectionRequest r where r.diary.user.id = :userId)
			""")
	int updateAllCorrectionAiNameByUserIdAndAiName(@Param("userId") Long userId, @Param("aiName") String aiName,
			@Param("newAiName") String newAiName);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Correction c set c.aiName = :newAiName
			where c.ai = true and c.aiGroupId = :groupId and c.aiName = :aiName
			""")
	int updateAllCorrectionAiNameByAiGroupIdAndAiName(@Param("groupId") Long groupId, @Param("aiName") String aiName,
			@Param("newAiName") String newAiName);

	@Query("select c.request.id from Correction c where c.corrector.id = :correctorId")
	List<Long> findAllRequestIdByCorrectorId(@Param("correctorId") Long correctorId);

	/**
	 * 이 사람이 교정한 일기 수. 별 옮김 여부와 상관없이 센다. AI 교정은 교정한 사람이 없어 빠지고, 숨겨진 교정도 뺀다.
	 */
	@Query("""
			select count(distinct c.request.diary.id) from Correction c
			where c.corrector.id = :correctorId and c.hiddenAt is null
			""")
	long countCorrectedDiaryByCorrectorId(@Param("correctorId") Long correctorId);

	/**
	 * 보관함에 옮긴 별 수. 별은 교정 하나에 하나라 교정 건수로 센다. 숨겨진 교정은 뺀다.
	 */
	@Query("""
			select count(c) from Correction c
			where c.corrector.id = :correctorId and c.hiddenAt is null and c.starCollectedAt is not null
			""")
	long countCollectedStarByCorrectorId(@Param("correctorId") Long correctorId);

	/**
	 * 아직 보관함에 옮기지 않은 별 수. 숨겨진 교정은 뺀다.
	 */
	@Query("""
			select count(c) from Correction c
			where c.corrector.id = :correctorId and c.hiddenAt is null and c.starCollectedAt is null
			""")
	long countUncollectedStarByCorrectorId(@Param("correctorId") Long correctorId);

	/**
	 * 옮기지 않은 별 중 가장 오래된 하나를 옮긴다. 동시에 눌러도 행 잠금(skip locked)으로 서로 다른 별을 옮기고,
	 * 남은 별보다 많이 옮겨지지 않는다. 옮길 별이 없으면 0을 돌려준다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			update corrections set star_collected_at = now()
			where id = (
				select id from corrections
				where corrector_id = :correctorId and hidden_at is null and star_collected_at is null
				order by id
				limit 1
				for update skip locked
			)
			""", nativeQuery = true)
	int updateOldestUncollectedStarCollected(@Param("correctorId") Long correctorId);

}
