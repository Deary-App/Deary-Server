package com.deary.server.domain.diary.repository;

import com.deary.server.domain.diary.entity.Diary;
import com.deary.server.domain.profile.entity.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiaryRepository extends JpaRepository<Diary, Long> {

	Optional<Diary> findDiaryByUserIdAndDiaryDate(Long userId, LocalDate diaryDate);

	List<Diary> findAllDiaryByUserIdAndDiaryDateBetweenOrderByDiaryDateAsc(Long userId, LocalDate from, LocalDate to);

	@Query("""
			select d from Diary d
			where (:language is null or d.language = :language)
			and (:cursor is null or d.id < :cursor)
			and d.isPublic = true
			and d.hiddenAt is null
			and d.user.suspendedAt is null
			and not exists (
				select b.id from UserBlock b
				where b.blocker.id = :viewerId and b.blocked.id = d.user.id
			)
			and not exists (
				select b.id from UserBlock b
				where b.blocker.id = d.user.id and b.blocked.id = :viewerId
			)
			and not exists (
				select r.id from Report r
				where r.reporter.id = :viewerId
				and r.targetType = com.deary.server.domain.report.entity.ReportTargetType.DIARY
				and r.targetId = d.id
			)
			order by d.id desc
			""")
	List<Diary> findAllPublicDiary(@Param("viewerId") Long viewerId, @Param("language") Language language,
			@Param("cursor") Long cursor, Limit limit);

	@Query("""
			select d from Diary d
			join d.diaryGroups dg
			where dg.group.id = :groupId and (:userId is null or d.user.id = :userId)
			""")
	List<Diary> findAllDiaryByGroupId(@Param("groupId") Long groupId, @Param("userId") Long userId);

	/**
	 * 그룹 탭: 그 그룹에 공개한 기록을 최신순으로(언어 필터 없음). 멤버인지는 호출하는 쪽에서 확인한다.
	 */
	@Query("""
			select d from Diary d
			join d.diaryGroups dg
			where dg.group.id = :groupId
			and (:cursor is null or d.id < :cursor)
			and d.hiddenAt is null
			and d.user.suspendedAt is null
			and not exists (
				select b.id from UserBlock b
				where b.blocker.id = :viewerId and b.blocked.id = d.user.id
			)
			and not exists (
				select b.id from UserBlock b
				where b.blocker.id = d.user.id and b.blocked.id = :viewerId
			)
			and not exists (
				select r.id from Report r
				where r.reporter.id = :viewerId
				and r.targetType = com.deary.server.domain.report.entity.ReportTargetType.DIARY
				and r.targetId = d.id
			)
			order by d.id desc
			""")
	List<Diary> findAllGroupDiary(@Param("viewerId") Long viewerId, @Param("groupId") Long groupId,
			@Param("cursor") Long cursor, Limit limit);

	/**
	 * 한 사용자의 그 달 공개 기록을 날짜순으로. 볼 수 있는 조건은 최신순 목록(findAllPublicDiaryByUserId)과 같다.
	 */
	@Query("""
			select d from Diary d
			where d.user.id = :userId
			and d.diaryDate between :from and :to
			and (d.user.id = :viewerId or (d.isPublic = true and d.hiddenAt is null and d.user.suspendedAt is null))
			and not exists (
				select r.id from Report r
				where r.reporter.id = :viewerId
				and r.targetType = com.deary.server.domain.report.entity.ReportTargetType.DIARY
				and r.targetId = d.id
			)
			order by d.diaryDate asc
			""")
	List<Diary> findAllPublicDiaryByUserIdAndDiaryDateBetween(@Param("viewerId") Long viewerId,
			@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

	@Query("""
			select d from Diary d
			where d.user.id = :userId
			and (:cursor is null or d.id < :cursor)
			and (d.user.id = :viewerId or (d.isPublic = true and d.hiddenAt is null and d.user.suspendedAt is null))
			and not exists (
				select r.id from Report r
				where r.reporter.id = :viewerId
				and r.targetType = com.deary.server.domain.report.entity.ReportTargetType.DIARY
				and r.targetId = d.id
			)
			order by d.id desc
			""")
	List<Diary> findAllPublicDiaryByUserId(@Param("viewerId") Long viewerId, @Param("userId") Long userId,
			@Param("cursor") Long cursor, Limit limit);

}
