package com.deary.server.domain.terms.repository;

import com.deary.server.domain.terms.entity.UserConsent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserConsentRepository extends JpaRepository<UserConsent, Long> {

	@Query("""
			select c from UserConsent c
			where c.user.id = :userId
			and c.id in (
				select max(latest.id) from UserConsent latest
				where latest.user.id = :userId
				group by latest.terms.id
			)
			""")
	List<UserConsent> findAllLatestUserConsentByUserId(@Param("userId") Long userId);

	@Query("""
			select c from UserConsent c
			where c.id = (
				select max(latest.id) from UserConsent latest
				where latest.user.id = :userId and latest.terms.id = :termsId
			)
			""")
	Optional<UserConsent> findLatestUserConsent(@Param("userId") Long userId, @Param("termsId") Long termsId);

	/**
	 * 이 약관에 대한 최신 동의가 '동의'인 사용자 ID.
	 */
	@Query("""
			select c.user.id from UserConsent c
			where c.agreed = true
			and c.id in (
				select max(latest.id) from UserConsent latest
				where latest.terms.id = :termsId
				group by latest.user.id
			)
			""")
	List<Long> findAllAgreedUserIdByTermsId(@Param("termsId") Long termsId);

}
