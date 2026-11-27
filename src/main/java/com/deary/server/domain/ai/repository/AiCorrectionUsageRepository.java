package com.deary.server.domain.ai.repository;

import com.deary.server.domain.ai.entity.AiCorrectionUsage;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiCorrectionUsageRepository extends JpaRepository<AiCorrectionUsage, Long> {

	/**
	 * 하루 횟수에 세는 AI 교정 수. 공급자가 한 번도 응답하지 않고 끝난 것(API 오류)만 뺀다.
	 */
	@Query("""
			select count(u) from AiCorrectionUsage u
			where u.userId = :userId and u.usageDate = :usageDate
			and (u.endedAt is null or u.callCount > 0)
			""")
	long countChargedAiCorrectionUsage(@Param("userId") Long userId, @Param("usageDate") LocalDate usageDate);

	/**
	 * 서비스 전체에서 그날 공급자가 응답한 AI 호출 수.
	 */
	@Query("select coalesce(sum(u.callCount), 0) from AiCorrectionUsage u where u.usageDate = :usageDate")
	long sumAiCorrectionCallCountByUsageDate(@Param("usageDate") LocalDate usageDate);

	/**
	 * 이 교정 요청에서 아직 끝나지 않은(다시 시도 중인) AI 교정.
	 */
	Optional<AiCorrectionUsage> findFirstAiCorrectionUsageByCorrectionRequestIdAndEndedAtIsNullOrderByIdDesc(
			Long correctionRequestId);

}
