package com.deary.server.domain.profile.dto.response;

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
		@Schema(description = "지금까지 교정한 일기 수(사람 교정만, 숨겨진 교정 제외)")
		long correctedDiaryCount
) {

	public static PublicProfileFindResponse of(Profile profile, String profileImageUrl, Integer age,
			long correctedDiaryCount) {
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
				correctedDiaryCount
		);
	}

}
