package com.deary.server.domain.correction.repository;

import com.deary.server.domain.correction.entity.CorrectionRequest;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CorrectionRequestRepository extends JpaRepository<CorrectionRequest, Long> {

	Optional<CorrectionRequest> findCorrectionRequestByDiaryId(Long diaryId);

	List<CorrectionRequest> findAllCorrectionRequestByDiaryIdIn(Collection<Long> diaryIds);

	List<CorrectionRequest> findAllCorrectionRequestByClaimedById(Long userId);

	/**
	 * AI 교정 예정 시각이 지났고, 교정 전이며, 사람이 맡고 있지 않은(또는 맡은 시간이 지난) 요청.
	 * 숨긴 기록과 정지된 작성자의 기록은 뺀다.
	 */
	@Query("""
			select r.id from CorrectionRequest r
			where r.aiDueAt <= :now
			and (r.status = com.deary.server.domain.correction.entity.CorrectionRequestStatus.OPEN
				or (r.status = com.deary.server.domain.correction.entity.CorrectionRequestStatus.CLAIMED
					and r.claimExpiresAt <= :now))
			and r.diary.hiddenAt is null and r.diary.user.suspendedAt is null
			order by r.aiDueAt
			""")
	List<Long> findAllAiDueRequestId(@Param("now") Instant now, Limit limit);

	/**
	 * 정한 기간에 쓴 기록 중 아직 교정이 없고 AI 교정도 잡혀 있지 않은 요청. "교정이 아직 없어요" 알림 대상을 찾을 때 쓴다.
	 */
	@Query("""
			select r from CorrectionRequest r
			join fetch r.diary d
			where r.status <> com.deary.server.domain.correction.entity.CorrectionRequestStatus.COMPLETED
			and r.aiDueAt is null and r.aiRequestedAt is null
			and d.createdAt > :since and d.createdAt <= :until
			and d.isPublic = true and d.hiddenAt is null and d.user.suspendedAt is null
			order by d.createdAt
			""")
	List<CorrectionRequest> findAllUncorrectedRequestCreatedBetween(@Param("since") Instant since,
			@Param("until") Instant until);

	@Query("""
			select r from CorrectionRequest r
			join fetch r.diary
			where r.diary.user.id = :userId and r.aiDueAt is not null
			""")
	List<CorrectionRequest> findAllAiScheduledRequestByUserId(@Param("userId") Long userId);

	/**
	 * 오늘 하루 횟수에 센 AI 교정 수. 실패한 요청과, AI가 아니라 사람이 먼저 교정한 요청은 세지 않는다.
	 */
	@Query("""
			select count(r) from CorrectionRequest r
			where r.diary.user.id = :userId and r.aiRequestedAt >= :since and r.aiFailedAt is null
			and (r.status <> com.deary.server.domain.correction.entity.CorrectionRequestStatus.COMPLETED
				or exists (select c.id from Correction c where c.request = r and c.ai = true))
			""")
	long countAiRequestedSince(@Param("userId") Long userId, @Param("since") Instant since);

	@Query("""
			select r.diary.id from CorrectionRequest r
			where r.diary.user.id = :userId and r.aiFailedAt is not null and r.aiFailureNotifiedAt is null
			and r.status <> com.deary.server.domain.correction.entity.CorrectionRequestStatus.COMPLETED
			order by r.aiFailedAt desc
			""")
	List<Long> findAllAiFailureNotNotifiedDiaryId(@Param("userId") Long userId, Limit limit);

}
