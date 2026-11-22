package com.deary.server.domain.group.repository;

import com.deary.server.domain.group.entity.Group;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupRepository extends JpaRepository<Group, Long> {

	Optional<Group> findGroupByInviteCodeAndDeletedAtIsNull(String inviteCode);

	boolean existsGroupByInviteCode(String inviteCode);

	/**
	 * 정원(30명)을 넘지 않도록 들어오기를 그룹마다 한 번에 하나씩 처리할 때 그룹 행을 잠근다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select g from Group g where g.id = :id")
	Optional<Group> findGroupForUpdate(@Param("id") Long id);

}
