package com.deary.server.domain.group.repository;

import com.deary.server.domain.group.entity.GroupMember;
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

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from GroupMember m where m.group.id = :groupId")
	int deleteAllGroupMemberByGroupId(@Param("groupId") Long groupId);

	interface GroupMemberCount {

		Long getGroupId();

		long getMemberCount();

	}

}
