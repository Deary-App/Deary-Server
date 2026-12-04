package com.deary.server.domain.group.service;

import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.service.AiProfileService;
import com.deary.server.domain.group.dto.request.GroupAiProfileModifyRequest;
import com.deary.server.domain.group.dto.request.GroupNotificationModifyRequest;
import com.deary.server.domain.group.dto.request.GroupSaveRequest;
import com.deary.server.domain.group.dto.response.GroupAiProfileFindResponse;
import com.deary.server.domain.group.dto.response.GroupFindAllResponse;
import com.deary.server.domain.group.dto.response.GroupFindResponse;
import com.deary.server.domain.group.dto.response.GroupInviteFindResponse;
import com.deary.server.domain.group.dto.response.GroupMemberFindAllResponse;
import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.group.entity.GroupBan;
import com.deary.server.domain.group.entity.GroupMember;
import com.deary.server.domain.group.entity.GroupRole;
import com.deary.server.domain.group.event.GroupDeletedEvent;
import com.deary.server.domain.group.event.GroupMemberLeftEvent;
import com.deary.server.domain.group.event.GroupProfileChangedEvent;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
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
	private final ApplicationEventPublisher eventPublisher;
	private final AiProfileService aiProfileService;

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
		eventPublisher.publishEvent(new GroupProfileChangedEvent(group.getId()));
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
						member.getRole(),
						member.isDiaryNotification()))
				.toList());
	}

	@Transactional(readOnly = true)
	public Set<Long> findAllMyGroupId(Long userId) {
		return Set.copyOf(groupMemberRepository.findAllGroupIdByUserId(userId));
	}

	/**
	 * 삭제되지 않은 그룹의 멤버 사용자 ID. 운영자 푸시의 대상으로 쓴다. 없는 그룹이거나 삭제된 그룹이면 비어 있다.
	 */
	@Transactional(readOnly = true)
	public List<Long> findAllGroupMemberUserId(Long groupId) {
		return groupMemberRepository.findAllUserIdByGroupId(groupId);
	}

	/**
	 * 그룹에 공개한 새 기록을 알릴 사람. 작성자 본인·서로 차단한 사람·정지된 사람은 빼고, 여러 그룹에 함께 있어도 한 번만 넣는다.
	 * 알림을 켜 둔 그룹이 있으면 그 그룹(먼저 들어간 그룹 우선)으로 알린다.
	 */
	@Transactional(readOnly = true)
	public List<GroupDiaryRecipient> findAllGroupDiaryRecipient(Long diaryId, Long authorId) {
		Map<Long, GroupMember> chosen = new LinkedHashMap<>();
		for (GroupMember member : groupMemberRepository.findAllGroupDiaryRecipient(diaryId, authorId)) {
			chosen.merge(member.getUser().getId(), member,
					(current, candidate) -> !current.isDiaryNotification() && candidate.isDiaryNotification() ? candidate : current);
		}
		return chosen.entrySet().stream()
				.map(entry -> new GroupDiaryRecipient(entry.getKey(), entry.getValue().getGroup().getId(),
						entry.getValue().getGroup().getName(), entry.getValue().isDiaryNotification()))
				.toList();
	}

	/**
	 * 기록을 공개할 그룹. 모두 내가 멤버인 그룹이어야 하고, 아니면 GROUP_NOT_FOUND다.
	 */
	@Transactional(readOnly = true)
	public List<Group> findAllJoinedGroup(Long userId, Collection<Long> groupIds) {
		Map<Long, Group> groups = groupMemberRepository.findAllGroupMemberByUserId(userId).stream()
				.map(GroupMember::getGroup)
				.filter(group -> !group.isDeleted())
				.collect(Collectors.toMap(Group::getId, Function.identity()));
		return groupIds.stream().distinct()
				.map(groupId -> Optional.ofNullable(groups.get(groupId))
						.orElseThrow(() -> new CustomException(GroupErrorCode.GROUP_NOT_FOUND)))
				.toList();
	}

	/**
	 * 삭제되지 않은 그룹의 그룹장. 그룹 신고의 대상 사용자로 쓴다.
	 */
	@Transactional(readOnly = true)
	public Optional<User> findGroupOwner(Long groupId) {
		return groupMemberRepository.findAllGroupMemberByGroupId(groupId).stream()
				.filter(GroupMember::isOwner)
				.filter(owner -> !owner.getGroup().isDeleted())
				.map(GroupMember::getUser)
				.findFirst();
	}

	/**
	 * 자동 검수에 보낼 그룹 이름·그룹 AI 내용. 삭제된 그룹이면 비어 있다.
	 */
	@Transactional(readOnly = true)
	public Optional<GroupModerationContent> findGroupModerationContent(Long groupId) {
		return groupRepository.findById(groupId)
				.filter(group -> !group.isDeleted())
				.map(group -> {
					AiProfileInfo ai = aiProfileService.findGroupAiProfileInfo(groupId);
					String text = group.getName() + "\n" + ai.name() + (ai.customTone() == null ? "" : "\n" + ai.customTone());
					return new GroupModerationContent(text, aiProfileService.aiProfileImageUrl(ai.imagePath()));
				});
	}

	/**
	 * 운영자가 그룹 신고를 숨김 처리하면 그룹 AI를 기본값으로 되돌린다. 그룹 이름은 숨길 수 없어 그대로 둔다.
	 *
	 * @return 되돌리기 전 그룹 AI 프로필. 저장한 적이 없으면 비어 있다
	 */
	@Transactional
	public Optional<AiProfileInfo> resetGroupAiProfile(Long groupId) {
		return aiProfileService.resetGroupAiProfile(groupId);
	}

	@Transactional(readOnly = true)
	public boolean isMember(Long userId, Long groupId) {
		return groupMemberRepository.findGroupMemberByGroupIdAndUserId(groupId, userId)
				.filter(member -> !member.getGroup().isDeleted())
				.isPresent();
	}

	@Transactional(readOnly = true)
	public GroupFindResponse findGroup(Long userId, Long groupId) {
		GroupMember membership = findMembership(userId, groupId);
		return toResponse(membership.getGroup(), membership, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	/**
	 * 이 그룹의 새 기록 알림(푸시)을 켜고 끈다. 멤버마다 따로 정한다.
	 */
	@Transactional
	public GroupFindResponse modifyGroupNotification(Long userId, Long groupId, GroupNotificationModifyRequest request) {
		findMembership(userId, groupId);
		groupMemberRepository.updateGroupMemberDiaryNotification(groupId, userId, request.diaryNotification(), Instant.now());
		GroupMember membership = findMembership(userId, groupId);
		return toResponse(membership.getGroup(), membership, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	@Transactional
	public GroupFindResponse modifyGroupName(Long userId, Long groupId, GroupSaveRequest request) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		owner.getGroup().rename(validName(request.name()));
		eventPublisher.publishEvent(new GroupProfileChangedEvent(groupId));
		return toResponse(owner.getGroup(), owner, groupMemberRepository.countGroupMemberByGroupId(groupId));
	}

	@Transactional(readOnly = true)
	public GroupAiProfileFindResponse findGroupAiProfile(Long userId, Long groupId) {
		GroupMember membership = findMembership(userId, groupId);
		return toAiProfileResponse(membership, aiProfileService.findGroupAiProfileInfo(groupId));
	}

	/**
	 * 그룹 AI(이름·사진·말투)와 기다리는 시간을 바꾼다. 그룹장만 할 수 있고, 저장한 뒤 자동 검수를 한다.
	 */
	@Transactional
	public GroupAiProfileFindResponse modifyGroupAiProfile(Long userId, Long groupId, GroupAiProfileModifyRequest request) {
		GroupMember owner = findOwnerMembership(userId, groupId);
		Group group = owner.getGroup();
		AiProfileInfo info = aiProfileService.modifyGroupAiProfile(group, request.name(), request.imagePath(),
				request.tone(), request.customTone());
		group.changeAiWaitingTime(request.waitingTime());
		eventPublisher.publishEvent(new GroupProfileChangedEvent(groupId));
		return toAiProfileResponse(owner, info);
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
		groupMemberRepository.flush();
		eventPublisher.publishEvent(new GroupMemberLeftEvent(groupId, memberUserId));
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
		groupMemberRepository.flush();
		eventPublisher.publishEvent(new GroupMemberLeftEvent(groupId, userId));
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
		// 그룹 삭제가 영속성 컨텍스트를 비우므로, 그룹 ID만 모은 뒤 그룹마다 새로 조회해 처리한다.
		List<Long> ownedGroupIds = groupMemberRepository.findAllGroupMemberByUserId(userId).stream()
				.filter(GroupMember::isOwner)
				.map(owner -> owner.getGroup().getId())
				.toList();
		for (Long groupId : ownedGroupIds) {
			groupMemberRepository.findAllGroupMemberByGroupId(groupId).stream()
					.filter(member -> !member.getUser().getId().equals(userId))
					.findFirst()
					.ifPresentOrElse(
							member -> groupMemberRepository.updateGroupMemberRole(member.getId(), GroupRole.OWNER, Instant.now()),
							() -> groupRepository.findById(groupId).ifPresent(this::deleteGroup));
		}
	}

	private void deleteGroup(Group group) {
		List<Long> memberUserIds = groupMemberRepository.findAllGroupMemberByGroupId(group.getId()).stream()
				.map(member -> member.getUser().getId())
				.toList();
		group.delete(Instant.now());
		groupMemberRepository.deleteAllGroupMemberByGroupId(group.getId());
		eventPublisher.publishEvent(new GroupDeletedEvent(group.getId(), memberUserIds));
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

	/**
	 * 그룹장인지 확인한다. 그룹 AI 사진 업로드처럼 다른 도메인에서 그룹장만 할 수 있는 일을 할 때 쓴다.
	 */
	@Transactional(readOnly = true)
	public void validateOwner(Long userId, Long groupId) {
		findOwnerMembership(userId, groupId);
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
				group.getInviteCode(), groupProperties.inviteUrlBase() + group.getInviteCode(), membership.isDiaryNotification());
	}

	private GroupAiProfileFindResponse toAiProfileResponse(GroupMember membership, AiProfileInfo info) {
		return new GroupAiProfileFindResponse(info.name(), info.imagePath(),
				aiProfileService.aiProfileImageUrl(info.imagePath()),
				info.tone(), info.customTone(), membership.getGroup().getAiWaitingTime(), membership.isOwner());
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
