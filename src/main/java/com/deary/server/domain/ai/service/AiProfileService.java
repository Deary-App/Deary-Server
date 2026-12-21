package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.dto.request.AiProfileModifyRequest;
import com.deary.server.domain.ai.dto.response.AiProfileFindResponse;
import com.deary.server.domain.ai.entity.AiProfile;
import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.ai.event.AiProfileChangedEvent;
import com.deary.server.domain.ai.exception.AiErrorCode;
import com.deary.server.domain.ai.repository.AiProfileRepository;
import com.deary.server.domain.group.entity.Group;
import com.deary.server.domain.upload.service.StoragePathPolicy;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.StorageClient;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 프로필. 내 AI와 그룹 AI 모두 AI 교정 결과로 다른 사람에게 보이므로 저장한 뒤 자동 검수를 한다.
 * AI 교정은 교정한 시점의 이름·사진을 따로 저장하므로, 사진을 바꿔도 이전 사진 파일은 지우지 않는다(회원 탈퇴 때 함께 지운다).
 */
@Service
@RequiredArgsConstructor
public class AiProfileService {

	private final AiProfileRepository aiProfileRepository;
	private final UserService userService;
	private final StoragePathPolicy storagePathPolicy;
	private final StorageClient storageClient;
	private final StorageProperties storageProperties;
	private final ApplicationEventPublisher eventPublisher;

	@Transactional(readOnly = true)
	public AiProfileFindResponse findMyAiProfile(Long userId) {
		userService.findUser(userId);
		return toResponse(findAiProfileInfo(userId));
	}

	@Transactional
	public AiProfileFindResponse modifyMyAiProfile(Long userId, AiProfileModifyRequest request) {
		if (request.imagePath() != null && (!storagePathPolicy.isOwnedProfileImagePath(userId, request.imagePath())
				|| !storageClient.isUploadedImageValid(storageProperties.profileBucket(), request.imagePath()))) {
			throw new CustomException(AiErrorCode.INVALID_AI_PROFILE_IMAGE);
		}
		AiProfileInfo info = toInfo(request.name(), request.imagePath(), request.tone(), request.customTone());
		aiProfileRepository.findAiProfileByUserId(userId)
				.ifPresentOrElse(
						profile -> profile.modify(info),
						() -> aiProfileRepository.save(AiProfile.create(userService.findUser(userId), info))
				);
		eventPublisher.publishEvent(new AiProfileChangedEvent(userId));
		return toResponse(info);
	}

	/**
	 * 저장한 AI 프로필이 없으면 기본값(Deary, 기본 사진, 기본 말투)을 돌려준다.
	 */
	@Transactional(readOnly = true)
	public AiProfileInfo findAiProfileInfo(Long userId) {
		return aiProfileRepository.findAiProfileByUserId(userId)
				.map(AiProfileService::toProfileInfo)
				.orElseGet(AiProfileService::defaultInfo);
	}

	/**
	 * 자동 검수에 보낼 내 AI 프로필. 저장한 적이 없으면 비어 있다.
	 */
	@Transactional(readOnly = true)
	public Optional<AiProfileInfo> findSavedAiProfileInfo(Long userId) {
		return aiProfileRepository.findAiProfileByUserId(userId).map(AiProfileService::toProfileInfo);
	}

	/**
	 * 그룹 AI. 저장한 적이 없으면 기본값(Deary, 기본 사진, 기본 말투)이다.
	 */
	@Transactional(readOnly = true)
	public AiProfileInfo findGroupAiProfileInfo(Long groupId) {
		return aiProfileRepository.findAiProfileByGroupId(groupId)
				.map(AiProfileService::toProfileInfo)
				.orElseGet(AiProfileService::defaultInfo);
	}

	/**
	 * 그룹 AI를 저장한다. 그룹장인지는 호출하는 쪽에서 확인한다. 사진은 그룹 AI 사진 업로드로 그룹 폴더에 올린 경로여야 하고,
	 * 그룹 폴더를 쓰기 전에 저장한 사진(예전 그룹장 폴더)은 그대로 둘 때만 받는다. 그래서 그룹장이 바뀌어도 사진을 유지할 수 있다.
	 */
	@Transactional
	public AiProfileInfo modifyGroupAiProfile(Group group, String name, String imagePath, AiTone tone,
			String customTone) {
		Optional<AiProfile> saved = aiProfileRepository.findAiProfileByGroupId(group.getId());
		boolean keepsSavedImage = saved.map(profile -> Objects.equals(profile.getImagePath(), imagePath)).orElse(false);
		if (imagePath != null && !keepsSavedImage
				&& (!storagePathPolicy.isGroupAiImagePath(group.getId(), imagePath)
				|| !storageClient.isUploadedImageValid(storageProperties.profileBucket(), imagePath))) {
			throw new CustomException(AiErrorCode.INVALID_AI_PROFILE_IMAGE);
		}
		AiProfileInfo info = toInfo(name, imagePath, tone, customTone);
		saved.ifPresentOrElse(
				profile -> profile.modify(info),
				() -> aiProfileRepository.save(AiProfile.createForGroup(group, info))
		);
		return info;
	}

	/**
	 * 운영자가 내 AI 신고를 숨김 처리하면 내 AI를 기본값으로 되돌린다.
	 *
	 * @return 되돌리기 전 AI 프로필. 저장한 적이 없으면 비어 있다
	 */
	@Transactional
	public Optional<AiProfileInfo> resetAiProfile(Long userId) {
		return aiProfileRepository.findAiProfileByUserId(userId).map(AiProfileService::reset);
	}

	/**
	 * 운영자가 그룹 신고를 숨김 처리하면 그룹 AI를 기본값으로 되돌린다.
	 *
	 * @return 되돌리기 전 그룹 AI 프로필. 저장한 적이 없으면 비어 있다
	 */
	@Transactional
	public Optional<AiProfileInfo> resetGroupAiProfile(Long groupId) {
		return aiProfileRepository.findAiProfileByGroupId(groupId).map(AiProfileService::reset);
	}

	public String aiProfileImageUrl(String imagePath) {
		return storageClient.publicUrl(imagePath);
	}

	private static AiProfileInfo reset(AiProfile profile) {
		AiProfileInfo previous = toProfileInfo(profile);
		profile.modify(defaultInfo());
		return previous;
	}

	private AiProfileInfo toInfo(String name, String imagePath, AiTone tone, String customTone) {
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
		return new AiProfileFindResponse(info.name(), info.imagePath(), aiProfileImageUrl(info.imagePath()), info.tone(),
				info.customTone());
	}

	private static AiProfileInfo toProfileInfo(AiProfile profile) {
		return new AiProfileInfo(profile.getName(), profile.getImagePath(), profile.getTone(), profile.getCustomTone());
	}

	private static AiProfileInfo defaultInfo() {
		return new AiProfileInfo(AiProfile.DEFAULT_NAME, null, AiTone.DEFAULT, null);
	}

}
