package com.deary.server.domain.ai.controller;

import com.deary.server.domain.ai.dto.request.AiCorrectionSettingModifyRequest;
import com.deary.server.domain.ai.dto.response.AiCorrectionSettingFindResponse;
import com.deary.server.domain.ai.service.AiCorrectionSettingService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import com.deary.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI Correction", description = "AI 교정 설정")
@RestController
@RequestMapping("/api/v1/users/me/ai-correction-setting")
@RequiredArgsConstructor
public class AiCorrectionSettingController {

	private final AiCorrectionSettingService aiCorrectionSettingService;

	@Operation(summary = "내 AI 교정 설정", description = "AI 교정 켜짐 여부와 기다리는 시간을 조회한다. 켜짐 여부는 AI 교정 약관(AI_CORRECTION)의 최신 동의 여부와 같고, 한 번도 정하지 않았으면 꺼짐·1일이다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "탈퇴한 사용자 (USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping
	public BaseResponse<AiCorrectionSettingFindResponse> readAiCorrectionSetting(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("AI 교정 설정을 조회했습니다.", aiCorrectionSettingService.findAiCorrectionSetting(authUser.userId()));
	}

	@Operation(summary = "AI 교정 설정 수정", description = "AI 교정을 켜고 끄고 기다리는 시간을 바꾼다. 켜짐 여부가 바뀌면 AI 교정 약관(AI_CORRECTION) 동의·철회가 이력으로 저장되므로, 약관 동의 상태(GET /users/me/consents)에도 같은 값이 보인다. 가입 화면의 [선택] AI 교정 받기는 기존 약관 동의 저장 API로 보낸다. 새로 켜면 앞으로 쓸 기록부터 AI 교정이 예약되므로, \"교정이 아직 없어요\" 알림(AI_NUDGE)에서 [계속 받기]를 누르면 이 API로 켜고 그 기록은 AI에게 바로 받기(POST /diaries/{diaryId}/ai-correction)를 함께 호출한다. [이번만]은 AI에게 바로 받기만 호출한다.")
	@ApiResponse(responseCode = "200", description = "수정 성공. 수정 후 설정을 반환")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT, COMMON_INVALID_REQUEST_BODY)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "탈퇴한 사용자 (USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping
	public BaseResponse<AiCorrectionSettingFindResponse> updateAiCorrectionSetting(
			@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody AiCorrectionSettingModifyRequest request
	) {
		return BaseResponse.ok("AI 교정 설정을 수정했습니다.", aiCorrectionSettingService.modifyAiCorrectionSetting(authUser.userId(), request));
	}

}
