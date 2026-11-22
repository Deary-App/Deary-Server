package com.deary.server.domain.ai.repository;

import com.deary.server.domain.ai.entity.AiCorrectionSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiCorrectionSettingRepository extends JpaRepository<AiCorrectionSetting, Long> {
}
