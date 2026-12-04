package com.deary.server.domain.ai.controller;

import com.deary.server.domain.ai.dto.request.AiProfileModifyRequest;
import com.deary.server.domain.ai.dto.response.AiProfileFindResponse;
import com.deary.server.domain.ai.service.AiProfileService;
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
@RequestMapping("/api/v1/users/me/ai-profile")
@RequiredArgsConstructor
public class AiProfileController {

	private final AiProfileService aiProfileService;

	@Operation(summary = "내 AI 프로필", description = "내 AI 교정 결과에 보일 AI 이름·사진·말투를 조회한다. AI 교정 결과를 보는 다른 사람에게도 이 이름·사진이 보인다. 저장한 적이 없으면 이름 Deary, 기본 사진(null), 말투 DEFAULT다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "탈퇴한 사용자 (USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping
	public BaseResponse<AiProfileFindResponse> readMyAiProfile(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("AI 프로필을 조회했습니다.", aiProfileService.findMyAiProfile(authUser.userId()));
	}

	@Operation(summary = "내 AI 프로필 수정", description = "AI 이름·사진·말투를 저장한다. 사진은 프로필 사진 업로드 URL 발급(POST /uploads/profile-image)으로 올린 뒤 받은 path를 imagePath에 보내고, 기본 사진으로 돌리려면 null을 보낸다. 말투가 CUSTOM이면 customTone이 필수다. 이미 받은 AI 교정은 교정한 시점의 이름·사진 그대로 보이고, 이후 AI 교정부터 바뀐다. 저장한 뒤 자동 검수를 하고, 걸리면 숨기지 않고 신고함 대기에 올린다. 운영자가 숨김 처리하면 기본값(Deary, 기본 사진, 기본 말투)으로 돌아간다.")
	@ApiResponse(responseCode = "200", description = "저장 성공. 저장 후 AI 프로필을 반환")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT, COMMON_INVALID_REQUEST_BODY), 내 사진 경로가 아님 (AI_PROFILE_INVALID_IMAGE), 직접 입력 말투 누락 (AI_PROFILE_CUSTOM_TONE_REQUIRED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "401", description = "인증 실패 (COMMON_UNAUTHORIZED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "탈퇴한 사용자 (USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping
	public BaseResponse<AiProfileFindResponse> updateMyAiProfile(
			@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody AiProfileModifyRequest request
	) {
		return BaseResponse.ok("AI 프로필을 저장했습니다.", aiProfileService.modifyMyAiProfile(authUser.userId(), request));
	}

}
