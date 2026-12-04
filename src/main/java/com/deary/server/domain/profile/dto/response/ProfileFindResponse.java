package com.deary.server.domain.profile.dto.response;

import com.deary.server.domain.profile.entity.Gender;
import com.deary.server.domain.profile.entity.Language;
import com.deary.server.domain.profile.entity.LearningLevel;
import com.deary.server.domain.profile.entity.Profile;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record ProfileFindResponse(
		Long userId,
		String email,
		String nickname,
		LocalDate birthDate,
		String nationality,
		Language nativeLanguage,
		Language learningLanguage,
		LearningLevel learningLevel,
		Gender gender,
		String profileImagePath,
		String profileImageUrl,
		@Schema(description = "자기소개. 숨겨졌어도 본인에게는 보인다")
		String bio,
		@Schema(description = "자기소개가 자동 검수·운영자 처리로 숨겨져 다른 사람에게 보이지 않는지")
		boolean bioHidden,
		Long version
) {

	public static ProfileFindResponse of(Profile profile, String email, String profileImageUrl) {
		return new ProfileFindResponse(
				profile.getUserId(),
				email,
				profile.getNickname(),
				profile.getBirthDate(),
				profile.getNationality(),
				profile.getNativeLanguage(),
				profile.getLearningLanguage(),
				profile.getLearningLevel(),
				profile.getGender(),
				profile.getProfileImagePath(),
				profileImageUrl,
				profile.getBio(),
				profile.isBioHidden(),
				profile.getVersion()
		);
	}

}
