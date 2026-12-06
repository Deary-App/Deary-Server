package com.deary.server.domain.profile.dto.response;

import com.deary.server.domain.message.entity.MessageSendStatus;
import com.deary.server.domain.profile.entity.Gender;
import com.deary.server.domain.profile.entity.Language;
import com.deary.server.domain.profile.entity.LearningLevel;
import com.deary.server.domain.profile.entity.Profile;
import io.swagger.v3.oas.annotations.media.Schema;

public record PublicProfileFindResponse(
		Long userId,
		String nickname,
		String profileImagePath,
		String profileImageUrl,
		String nationality,
		Language nativeLanguage,
		Language learningLanguage,
		LearningLevel learningLevel,
		Integer age,
		Gender gender,
		@Schema(description = "자기소개. 없거나 숨겨졌으면 null")
		String bio,
		@Schema(description = "지금까지 교정한 일기 수(별 옮김 여부와 상관없이 전체, 숨겨진 교정 제외)")
		long correctedDiaryCount,
		@Schema(description = "종이별 보관함에 옮긴 별 수(상자 안 별). 내 프로필·다른 사람 프로필 모두 준다")
		long collectedStarCount,
		@Schema(description = "아직 보관함에 옮기지 않은 별 수(보관함 오른쪽 위 별 안의 숫자). 내 프로필일 때만 있고 다른 사람이 보면 null")
		Long uncollectedStarCount,
		@Schema(description = "이 사람에게 쪽지를 보낼 수 있는지 (SENDABLE: 보낼 수 있음, NO_INTERACTION: 교류 없음, WAITING_REPLY: 답장 기다리는 중). SENDABLE일 때만 쪽지 아이콘을 켠다. 내 프로필이면 null")
		MessageSendStatus messageSendStatus
) {

	public static PublicProfileFindResponse of(Profile profile, String profileImageUrl, Integer age,
			long correctedDiaryCount, long collectedStarCount, Long uncollectedStarCount, MessageSendStatus messageSendStatus) {
		return new PublicProfileFindResponse(
				profile.getUserId(),
				profile.getNickname(),
				profile.getProfileImagePath(),
				profileImageUrl,
				profile.getNationality(),
				profile.getNativeLanguage(),
				profile.getLearningLanguage(),
				profile.getLearningLevel(),
				age,
				profile.getGender() == Gender.UNDISCLOSED ? null : profile.getGender(),
				profile.publicBio(),
				correctedDiaryCount,
				collectedStarCount,
				uncollectedStarCount,
				messageSendStatus
		);
	}

}
