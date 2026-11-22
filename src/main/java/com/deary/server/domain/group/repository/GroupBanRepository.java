package com.deary.server.domain.group.repository;

import com.deary.server.domain.group.entity.GroupBan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupBanRepository extends JpaRepository<GroupBan, Long> {

	boolean existsGroupBanByGroupIdAndUserId(Long groupId, Long userId);

}
