package com.deary.server.domain.ai.service;

import com.deary.server.domain.ai.dto.request.AiProfileModifyRequest;
import com.deary.server.domain.ai.dto.response.AiProfileFindResponse;
import com.deary.server.domain.ai.entity.AiProfile;
import com.deary.server.domain.ai.entity.AiProfileInfo;
import com.deary.server.domain.ai.entity.AiTone;
import com.deary.server.domain.ai.exception.AiErrorCode;
import com.deary.server.domain.ai.repository.AiProfileRepository;
import com.deary.server.domain.upload.service.StoragePathPolicy;
import com.deary.server.domain.user.service.UserService;
import com.deary.server.global.exception.CustomException;
import com.deary.server.global.storage.StorageProperties;
import com.deary.server.global.storage.SupabaseStorageClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 AI 프로필. 나에게만 보이는 설정이라 자동 검수는 하지 않는다.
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

	public String aiProfileImageUrl(AiProfileInfo info) {
		return storageClient.publicUrl(storageProperties.profileBucket(), info.imagePath());
	}

	private AiProfileInfo toInfo(Long userId, AiProfileModifyRequest request) {
		if (request.imagePath() != null && !storagePathPolicy.isOwnedProfileImagePath(userId, request.imagePath())) {
			throw new CustomException(AiErrorCode.INVALID_AI_PROFILE_IMAGE);
		}
		String customTone = null;
		if (request.tone() == AiTone.CUSTOM) {
			if (request.customTone() == null || request.customTone().isBlank()) {
				throw new CustomException(AiErrorCode.CUSTOM_TONE_REQUIRED);
			}
			customTone = request.customTone().strip();
		}
		return new AiProfileInfo(request.name().strip(), request.imagePath(), request.tone(), customTone);
	}

	private AiProfileFindResponse toResponse(AiProfileInfo info) {
		return new AiProfileFindResponse(info.name(), info.imagePath(), aiProfileImageUrl(info), info.tone(),
				info.customTone());
	}

	private static AiProfileInfo defaultInfo() {
		return new AiProfileInfo(AiProfile.DEFAULT_NAME, null, AiTone.DEFAULT, null);
	}

}
