package com.deary.server.domain.push.dto.request;

import com.deary.server.domain.push.entity.PushLanguage;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PushTokenSaveRequest(
		@Schema(description = "Expo 푸시 토큰", example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]")
		@NotBlank(message = "푸시 토큰을 보내 주세요.")
		@Size(max = 255, message = "푸시 토큰은 255자 이하여야 합니다.")
		@Pattern(regexp = "^Expo(nent)?PushToken\\[[^\\]]+\\]$", message = "Expo 푸시 토큰 형식이 아닙니다.")
		String token,

		@Schema(description = "알림 문구 언어(기기 언어)", example = "KO")
		@NotNull(message = "알림 언어를 보내 주세요.")
		PushLanguage language,

		@Schema(description = "앱 버전(선택). 새 종류 알림은 서버가 정한 버전 이상인 기기에만 보낸다", example = "1.5.0")
		@Size(max = 20, message = "앱 버전은 20자 이하여야 합니다.")
		@Pattern(regexp = "^\\d+(\\.\\d+){0,3}$", message = "앱 버전 형식이 아닙니다. 예: 1.5.0")
		String appVersion
) {
}
