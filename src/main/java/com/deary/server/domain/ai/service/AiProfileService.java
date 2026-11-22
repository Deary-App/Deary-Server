package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.dto.request.AiProfileModifyRequest;
import com.deary.server.domain.ai.dto.response.AiProfileFindResponse;
import com.deary.server.domain.ai.entity.AiProfile;
import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.ai.exception.AiErrorCode;
import com.deary.server.domain.ai.repository.AiProfileRepository;
import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.upload.service.StoragePathPolicy;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.SupabaseStorageClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 프로필. 내 AI는 나에게만 보이는 설정이라 자동 검수를 하지 않고, 그룹 AI는 멤버 모두에게 보여 자동 검수를 한다.
 */
@Service
@RequiredArgsConstructor
public class AiProfileService {

	private final AiProfileRepository aiProfileRepository;
	private final UserService userService;
	private final StoragePathPolicy storagePathPolicy;
	private final SupabaseStorageClient storageClient;
	private final StorageProperties storageProperties;

	@Transactional(readOnly = true)
	public AiProfileFindResponse findMyAiProfile(Long userId) {
		userService.findUser(userId);
		return toResponse(findAiProfileInfo(userId));
	}

	@Transactional
	public AiProfileFindResponse modifyMyAiProfile(Long userId, AiProfileModifyRequest request) {
		AiProfileInfo info = toInfo(userId, request);
		aiProfileRepository.findAiProfileByUserId(userId)
				.ifPresentOrElse(
						profile -> profile.modify(info),
						() -> aiProfileRepository.save(AiProfile.create(userService.findUser(userId), info))
				);
		return toResponse(info);
	}

	/**
	 * 저장한 AI 프로필이 없으면 기본값(Deary, 기본 사진, 기본 말투)을 돌려준다.
	 */
	@Transactional(readOnly = true)
	public AiProfileInfo findAiProfileInfo(Long userId) {
		return aiProfileRepository.findAiProfileByUserId(userId)
				.map(profile -> new AiProfileInfo(profile.getName(), profile.getImagePath(), profile.getTone(),
						profile.getCustomTone()))
				.orElseGet(AiProfileService::defaultInfo);
	}

	/**
	 * 그룹 AI. 저장한 적이 없으면 기본값(Deary, 기본 사진, 기본 말투)이다.
	 */
	@Transactional(readOnly = true)
	public AiProfileInfo findGroupAiProfileInfo(Long groupId) {
		return aiProfileRepository.findAiProfileByGroupId(groupId)
				.map(profile -> new AiProfileInfo(profile.getName(), profile.getImagePath(), profile.getTone(),
						profile.getCustomTone()))
				.orElseGet(AiProfileService::defaultInfo);
	}

	/**
	 * 그룹 AI를 저장한다. 그룹장인지는 호출하는 쪽에서 확인하고, 사진은 그룹장이 올린 경로여야 한다.
	 */
	@Transactional
	public AiProfileInfo modifyGroupAiProfile(Long ownerId, Group group, String name, String imagePath, AiTone tone,
			String customTone) {
		AiProfileInfo info = toInfo(ownerId, name, imagePath, tone, customTone);
		aiProfileRepository.findAiProfileByGroupId(group.getId())
				.ifPresentOrElse(
						profile -> profile.modify(info),
						() -> aiProfileRepository.save(AiProfile.createForGroup(group, info))
				);
		return info;
	}

	/**
	 * 운영자가 그룹 신고를 숨김 처리하면 그룹 AI를 기본값으로 되돌린다.
	 */
	@Transactional
	public void resetGroupAiProfile(Long groupId) {
		aiProfileRepository.findAiProfileByGroupId(groupId).ifPresent(profile -> profile.modify(defaultInfo()));
	}

	public String aiProfileImageUrl(AiProfileInfo info) {
		return storageClient.publicUrl(storageProperties.profileBucket(), info.imagePath());
	}

	private AiProfileInfo toInfo(Long userId, AiProfileModifyRequest request) {
		return toInfo(userId, request.name(), request.imagePath(), request.tone(), request.customTone());
	}

	private AiProfileInfo toInfo(Long userId, String name, String imagePath, AiTone tone, String customTone) {
		if (imagePath != null && !storagePathPolicy.isOwnedProfileImagePath(userId, imagePath)) {
			throw new CustomException(AiErrorCode.INVALID_AI_PROFILE_IMAGE);
		}
		String strippedTone = null;
		if (tone == AiTone.CUSTOM) {
			if (customTone == null || customTone.isBlank()) {
				throw new CustomException(AiErrorCode.CUSTOM_TONE_REQUIRED);
			}
			strippedTone = customTone.strip();
		}
		return new AiProfileInfo(name.strip(), imagePath, tone, strippedTone);
	}

	private AiProfileFindResponse toResponse(AiProfileInfo info) {
		return new AiProfileFindResponse(info.name(), info.imagePath(), aiProfileImageUrl(info), info.tone(),
				info.customTone());
	}

	private static AiProfileInfo defaultInfo() {
		return new AiProfileInfo(AiProfile.DEFAULT_NAME, null, AiTone.DEFAULT, null);
	}

}
