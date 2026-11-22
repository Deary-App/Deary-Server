package com.deary.server.domain.group.service;

import com.deary.server.domain.group.dto.request.GroupSaveRequest;
import com.deary.server.domain.group.dto.response.GroupFindAllResponse;
import com.deary.server.domain.group.dto.response.GroupFindResponse;
import com.deary.server.domain.group.dto.response.GroupInviteFindResponse;
import com.deary.server.domain.group.dto.response.GroupMemberFindAllResponse;
import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.group.entity.GroupBan;
import com.deary.server.domain.group.entity.GroupMember;
import com.deary.server.domain.group.entity.GroupRole;
import com.deary.server.domain.group.exception.GroupErrorCode;
import com.deary.server.domain.group.repository.GroupBanRepository;
import com.deary.server.domain.group.repository.GroupMemberRepository;
import com.deary.server.domain.group.repository.GroupRepository;
import com.deary.server.domain.profile.entity.Profile;
import com.deary.server.domain.profile.service.ProfileService;
import com.deary.server.domain.user.entity.User;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 그룹 만들기·관리와 그룹 코드로 들어오기. 사람당 그룹 수는 사용자 행을, 그룹 정원은 그룹 행을 잠그고 센다.
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(GroupProperties.class)
public class GroupService {

	private static final int MIN_NAME_LENGTH = 2;
	private static final int MAX_CODE_ATTEMPTS = 5;

	private final GroupRepository groupRepository;
	private final GroupMemberRepository groupMemberRepository;
	private final GroupBanRepository groupBanRepository;
	private final GroupProperties groupProperties;
	private final GroupInviteCodeGenerator inviteCodeGenerator;
	private final GroupInviteAttemptLimiter inviteAttemptLimiter;
	private final UserService userService;
	private final ProfileService profileService;

	@Transactional
	public GroupFindResponse generateGroup(Long userId, GroupSaveRequest request) {
		User user = userService.findUserForUpdate(userId);
		profileService.findProfile(userId);
		String name = validName(request.name());
		if (groupMemberRepository.countGroupMemberByUserId(userId) >= groupProperties.maxGroupsPerUser()) {
			throw new CustomException(GroupErrorCode.GROUP_LIMIT_EXCEEDED);
		}
		Group group = groupRepository.save(Group.create(name, newInviteCode()));
		GroupMember owner = groupMemberRepository.save(GroupMember.create(group, user, GroupRole.OWNER));
		return toResponse(group, owner, 1);
	}

	@Transactional(readOnly = true)
	public GroupFindAllResponse findAllMyGroup(Long userId) {
		List<GroupMember> memberships = groupMemberRepository.findAllGroupMemberByUserId(userId);
		Map<Long, Long> counts = memberships.isEmpty() ? Map.of()
				: groupMemberRepository.countAllGroupMemberByGroupIdIn(
								memberships.stream().map(member -> member.getGroup().getId()).toList())
						.stream()
						.collect(Collectors.toMap(GroupMemberRepository.GroupMemberCount::getGroupId,
								GroupMemberRepository.GroupMemberCount::getMemberCount));
		return new GroupFindAllResponse(memberships.stream()
				.map(member -> new GroupFindAllResponse.GroupSummary(
						member.getGroup().getId(),
						member.getGroup().getName(),
						counts.getOrDefault(member.getGroup().getId(), 0L),
						member.getRole()))
				.toList());
	}

	@Transactional(readOnly = true)
	public GroupFindResponse findGroup(Long userId, Long groupId) {
		GroupMember membership = findMembership(userId, groupId);
		return toResponse(membership.getGroup(), membership, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	@Transactional
	public GroupFindResponse modifyGroupName(Long userId, Long groupId, GroupSaveRequest request) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		owner.getGroup().rename(validName(request.name()));
		return toResponse(owner.getGroup(), owner, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	/**
	 * 그룹 코드를 새로 만든다. 이전 코드와 초대 링크는 바로 쓸 수 없게 된다.
	 */
	@Transactional
	public GroupFindResponse modifyInviteCode(Long userId, Long groupId) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		owner.getGroup().changeInviteCode(newInviteCode());
		return toResponse(owner.getGroup(), owner, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	/**
	 * 그룹을 삭제한다(soft delete). 멤버는 모두 빠지고 그룹 코드는 더 쓸 수 없다.
	 */
	@Transactional
	public void removeGroup(Long userId, Long groupId) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		deleteGroup(owner.getGroup());
	}

	@Transactional(readOnly = true)
	public GroupMemberFindAllResponse findAllGroupMember(Long userId, Long groupId) {
		findMembership(userId, groupId);
		List<GroupMember> members = groupMemberRepository.findAllGroupMemberByGroupId(groupId);
		Map<Long, Profile> profiles = profileService.findAllProfileById(
				members.stream().map(member -> member.getUser().getId()).toList());
		return new GroupMemberFindAllResponse(members.stream()
				.sorted(Comparator.comparing((GroupMember member) -> !member.isOwner())
						.thenComparing(GroupMember::getId))
				.map(member -> toMember(member, profiles.get(member.getUser().getId())))
				.toList());
	}

	/**
	 * 그룹장이 멤버를 내보낸다. 내보낸 사람은 같은 그룹에 다시 들어올 수 없다.
	 */
	@Transactional
	public void removeGroupMember(Long userId, Long groupId, Long memberUserId) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		GroupMember member = groupMemberRepository.findGroupMemberByGroupIdAndUserId(groupId, memberUserId)
				.orElseThrow(() -> new CustomException(GroupErrorCode.MEMBER_NOT_FOUND));
		if (member.isOwner()) {
			throw new CustomException(GroupErrorCode.CANNOT_REMOVE_OWNER);
		}
		groupMemberRepository.delete(member);
		if (!groupBanRepository.existsGroupBanByGroupIdAndUserId(groupId, memberUserId)) {
			groupBanRepository.save(GroupBan.create(owner.getGroup(), member.getUser()));
		}
	}

	@Transactional
	public void removeMyMembership(Long userId, Long groupId) {
		GroupMember membership = findMembership(userId, groupId);
		if (membership.isOwner()) {
			throw new CustomException(GroupErrorCode.OWNER_CANNOT_LEAVE);
		}
		groupMemberRepository.delete(membership);
	}

	/**
	 * 그룹 코드로 들어가기 전 미리보기. 들어갈 수 없는 경우(없는 코드·인원 초과·내보내진 사람·내 그룹 10개·이미 멤버)는
	 * 들어가기와 같은 오류로 알려 준다.
	 */
	@Transactional(readOnly = true)
	public GroupInviteFindResponse findGroupInvite(Long userId, String inviteCode) {
		Group group = findInvitedGroup(userId, inviteCode);
		long memberCount = groupMemberRepository.countGroupMemberByGroupId(group.getId());
		validateJoinable(userId, group, memberCount);
		return new GroupInviteFindResponse(group.getId(), group.getName(), memberCount);
	}

	@Transactional
	public GroupFindResponse handleGroupJoin(Long userId, String inviteCode) {
		User user = userService.findUserForUpdate(userId);
		profileService.findProfile(userId);
		Group found = findInvitedGroup(userId, inviteCode);
		Group group = groupRepository.findGroupForUpdate(found.getId())
				.filter(locked -> !locked.isDeleted())
				.orElseThrow(() -> new CustomException(GroupErrorCode.INVITE_NOT_FOUND));
		long memberCount = groupMemberRepository.countGroupMemberByGroupId(group.getId());
		validateJoinable(userId, group, memberCount);
		GroupMember member = groupMemberRepository.save(GroupMember.create(group, user, GroupRole.MEMBER));
		return toResponse(group, member, memberCount + 1);
	}

	/**
	 * 탈퇴할 때 그룹을 정리한다. 그룹장이면 가장 먼저 들어온 멤버가 그룹장이 되고, 다른 멤버가 없으면 그룹을 삭제한다.
	 * 멤버 행은 사용자 삭제 때 함께 지워진다.
	 */
	@Transactional
	public void handleMemberWithdrawal(Long userId) {
		groupMemberRepository.findAllGroupMemberByUserId(userId).stream()
				.filter(GroupMember::isOwner)
				.forEach(owner -> groupMemberRepository.findAllGroupMemberByGroupId(owner.getGroup().getId()).stream()
						.filter(member -> !member.getUser().getId().equals(userId))
						.findFirst()
						.ifPresentOrElse(GroupMember::promoteToOwner, () -> deleteGroup(owner.getGroup())));
	}

	private void deleteGroup(Group group) {
		group.delete(Instant.now());
		groupMemberRepository.deleteAllGroupMemberByGroupId(group.getId());
	}

	private Group findInvitedGroup(Long userId, String inviteCode) {
		inviteAttemptLimiter.checkAllowed(userId);
		String code = inviteCode == null ? "" : inviteCode.strip().toUpperCase();
		return groupRepository.findGroupByInviteCodeAndDeletedAtIsNull(code)
				.orElseGet(() -> {
					inviteAttemptLimiter.recordFailure(userId);
					throw new CustomException(GroupErrorCode.INVITE_NOT_FOUND);
				});
	}

	private void validateJoinable(Long userId, Group group, long memberCount) {
		if (groupMemberRepository.findGroupMemberByGroupIdAndUserId(group.getId(), userId).isPresent()) {
			throw new CustomException(GroupErrorCode.ALREADY_MEMBER);
		}
		if (groupBanRepository.existsGroupBanByGroupIdAndUserId(group.getId(), userId)) {
			throw new CustomException(GroupErrorCode.BANNED);
		}
		if (memberCount >= groupProperties.maxMembersPerGroup()) {
			throw new CustomException(GroupErrorCode.GROUP_FULL);
		}
		if (groupMemberRepository.countGroupMemberByUserId(userId) >= groupProperties.maxGroupsPerUser()) {
			throw new CustomException(GroupErrorCode.GROUP_LIMIT_EXCEEDED);
		}
	}

	// 멤버가 아니면 그룹이 없는 것과 같이 응답한다.
	private GroupMember findMembership(Long userId, Long groupId) {
		return groupMemberRepository.findGroupMemberByGroupIdAndUserId(groupId, userId)
				.filter(member -> !member.getGroup().isDeleted())
				.orElseThrow(() -> new CustomException(GroupErrorCode.GROUP_NOT_FOUND));
	}

	private GroupMember findOwnerMembership(Long userId, Long groupId) {
		GroupMember membership = findMembership(userId, groupId);
		if (!membership.isOwner()) {
			throw new CustomException(GroupErrorCode.NOT_OWNER);
		}
		return membership;
	}

	private String validName(String name) {
		String stripped = name == null ? "" : name.strip();
		if (stripped.length() < MIN_NAME_LENGTH || stripped.length() > 20) {
			throw new CustomException(GroupErrorCode.INVALID_NAME);
		}
		return stripped;
	}

	private String newInviteCode() {
		for (int i = 0; i < MAX_CODE_ATTEMPTS; i++) {
			String code = inviteCodeGenerator.generate();
			if (!groupRepository.existsGroupByInviteCode(code)) {
				return code;
			}
		}
		throw new IllegalStateException("그룹 코드를 만들지 못했습니다.");
	}

	private GroupFindResponse toResponse(Group group, GroupMember membership, long memberCount) {
		return new GroupFindResponse(group.getId(), group.getName(), memberCount, membership.getRole(),
				group.getInviteCode(), groupProperties.inviteUrlBase() + group.getInviteCode());
	}

	private GroupMemberFindAllResponse.Member toMember(GroupMember member, Profile profile) {
		return new GroupMemberFindAllResponse.Member(
				member.getUser().getId(),
				profile == null ? null : profile.getNickname(),
				profile == null ? null : profileService.profileImageUrl(profile),
				profile == null ? null : profile.getNativeLanguage(),
				profile == null ? null : profile.getLearningLanguage(),
				profile == null ? null : profile.getLearningLevel(),
				member.getRole());
	}

}
