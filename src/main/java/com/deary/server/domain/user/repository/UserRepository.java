package com.deary.server.domain.user.repository;

import com.deary.server.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

	boolean existsUserByIdAndSuspendedAtIsNotNull(Long id);

	/**
	 * 같은 사용자의 요청을 한 번에 하나씩 처리해야 할 때(하루 횟수 확인 등) 사용자 행을 잠근다.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findUserForUpdate(@Param("id") Long id);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from User u where u.id = :id")
	int deleteUserById(@Param("id") Long id);

}
