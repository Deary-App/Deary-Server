package com.deary.server.domain.ai.repository;

import com.deary.server.domain.ai.entity.AiProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiProfileRepository extends JpaRepository<AiProfile, Long> {

	Optional<AiProfile> findAiProfileByUserId(Long userId);

	Optional<AiProfile> findAiProfileByGroupId(Long groupId);

}
