package com.deary.server.domain.ai.repository;

import com.deary.server.domain.ai.entity.AiCorrectionSetting;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiCorrectionSettingRepository extends JpaRepository<AiCorrectionSetting, Long> {

	/**
	 * 설정 행이 없으면 기본값(1일)으로 만든다. 처음 저장하는 요청이 동시에 와도 한 번만 만들어진다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			insert into ai_correction_settings (user_id, waiting_time, created_at, updated_at)
			values (:userId, 'DAY_1', now(), now())
			on conflict (user_id) do nothing
			""", nativeQuery = true)
	int saveAiCorrectionSettingIfAbsent(@Param("userId") Long userId);

	/**
	 * 같은 사용자의 설정 변경을 한 번에 하나씩 처리하도록 설정 행을 잠근다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from AiCorrectionSetting s where s.userId = :userId")
	Optional<AiCorrectionSetting> findAiCorrectionSettingForUpdate(@Param("userId") Long userId);

}
