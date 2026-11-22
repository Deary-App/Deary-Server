package com.deary.server.domain.terms.repository;

import com.deary.server.domain.terms.entity.Terms;
import com.deary.server.domain.terms.entity.TermsType;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TermsRepository extends JpaRepository<Terms, Long> {

	/**
	 * 종류별 최신 버전 약관을 {@link TermsType} 선언 순서(목록에 보이는 순서)로 조회한다.
	 */
	default List<Terms> findAllCurrentTerms() {
		return findAllLatestTerms().stream()
				.sorted(Comparator.comparing(Terms::getType))
				.toList();
	}

	@Query("""
			select t from Terms t
			where t.id in (select max(latest.id) from Terms latest group by latest.type)
			""")
	List<Terms> findAllLatestTerms();

	@Query("""
			select t from Terms t
			where t.id = (select max(latest.id) from Terms latest where latest.type = :type)
			""")
	Optional<Terms> findCurrentTermsByType(@Param("type") TermsType type);

}
