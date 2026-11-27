package com.deary.server.domain.push.repository;

import com.deary.server.domain.push.entity.AdminPushExclusion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminPushExclusionRepository extends JpaRepository<AdminPushExclusion, Long> {

	Optional<AdminPushExclusion> findAdminPushExclusionByUserId(Long userId);

	@Query("select e.user.id from AdminPushExclusion e")
	List<Long> findAllExcludedUserId();

	@Query("select e from AdminPushExclusion e order by e.id desc")
	List<AdminPushExclusion> findAllAdminPushExclusion();

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from AdminPushExclusion e where e.user.id = :userId")
	int deleteAdminPushExclusionByUserId(@Param("userId") Long userId);

}
