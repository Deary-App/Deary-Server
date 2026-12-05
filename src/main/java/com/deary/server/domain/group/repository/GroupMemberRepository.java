package com.deary.server.domain.group.repository;

import com.deary.server.domain.group.entity.GroupMember;
import com.deary.server.domain.group.entity.GroupRole;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

	Optional<GroupMember> findGroupMemberByGroupIdAndUserId(Long groupId, Long userId);

	long countGroupMemberByGroupId(Long groupId);

	long countGroupMemberByUserId(Long userId);

	@Query("select m.group.id from GroupMember m where m.user.id = :userId")
	List<Long> findAllGroupIdByUserId(@Param("userId") Long userId);

	@Query("select m.user.id from GroupMember m where m.group.id = :groupId and m.group.deletedAt is null")
	List<Long> findAllUserIdByGroupId(@Param("groupId") Long groupId);

	/**
	 * 기록이 공개된 그룹들의 멤버. 작성자 본인, 작성자와 서로 차단한 사람, 정지된 사람, 삭제된 그룹은 뺀다.
	 * 한 사람이 여러 그룹에 있으면 그룹마다 한 행씩 나온다.
	 */
	@Query("""
			select m from GroupMember m
			join fetch m.group g
			join m.user u
			where g.id in (select dg.group.id from DiaryGroup dg where dg.diary.id = :diaryId)
			and g.deletedAt is null
			and u.id <> :authorId
			and u.suspendedAt is null
			and not exists (
				select b.id from UserBlock b
				where (b.blocker.id = :authorId and b.blocked.id = u.id)
				or (b.blocker.id = u.id and b.blocked.id = :authorId)
			)
			order by m.id
			""")
	List<GroupMember> findAllGroupDiaryRecipient(@Param("diaryId") Long diaryId, @Param("authorId") Long authorId);

	/**
	 * 들어온 순서(오래된 멤버 먼저).
	 */
	@Query("""
			select m from GroupMember m
			join fetch m.user
			where m.group.id = :groupId
			order by m.id
			""")
	List<GroupMember> findAllGroupMemberByGroupId(@Param("groupId") Long groupId);

	@Query("""
			select m from GroupMember m
			join fetch m.group
			where m.user.id = :userId
			order by m.id
			""")
	List<GroupMember> findAllGroupMemberByUserId(@Param("userId") Long userId);

	@Query("""
			select m.group.id as groupId, count(m) as memberCount from GroupMember m
			where m.group.id in :groupIds
			group by m.group.id
			""")
	List<GroupMemberCount> countAllGroupMemberByGroupIdIn(@Param("groupIds") List<Long> groupIds);

	/**
	 * 그룹 새 기록 알림만 바꾼다. 엔티티를 저장하면 읽은 뒤 바뀐 역할(그룹장 승격)까지 옛 값으로 덮어쓸 수 있어 이 칸만 갱신한다.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update GroupMember m set m.diaryNotification = :diaryNotification, m.updatedAt = :now
			where m.group.id = :groupId and m.user.id = :userId
			""")
	int updateGroupMemberDiaryNotification(@Param("groupId") Long groupId, @Param("userId") Long userId,
			@Param("diaryNotification") boolean diaryNotification, @Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			update GroupMember m set m.role = :role, m.updatedAt = :now
			where m.id = :memberId
			""")
	int updateGroupMemberRole(@Param("memberId") Long memberId, @Param("role") GroupRole role, @Param("now") Instant now);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from GroupMember m where m.group.id = :groupId")
	int deleteAllGroupMemberByGroupId(@Param("groupId") Long groupId);

	interface GroupMemberCount {

		Long getGroupId();

		long getMemberCount();

	}

}
