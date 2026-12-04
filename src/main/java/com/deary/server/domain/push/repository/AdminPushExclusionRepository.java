package com.deary.server.domain.push.repository;

import com.deary.server.domain.push.entity.AdminPushExclusion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * 운영자 푸시 제외 목록. 추가·삭제는 Supabase SQL 편집기에서만 하고, 서버는 발송할 때 읽기만 한다.
 */
public interface AdminPushExclusionRepository extends JpaRepository<AdminPushExclusion, Long> {

	@Query("select e.user.id from AdminPushExclusion e")
	List<Long> findAllExcludedUserId();

}
