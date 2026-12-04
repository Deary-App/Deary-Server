package com.deary.server.domain.ai.controller;

import com.deary.server.domain.ai.dto.response.AiCorrectionQuotaFindResponse;
import com.deary.server.domain.ai.service.AiCorrectionService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import com.deary.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI Correction", description = "AI 교정 설정")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AiCorrectionController {

	private final AiCorrectionService aiCorrectionService;

	@Operation(summary = "AI에게 바로 받기", description = "내 기록을 기다리지 않고 AI에게 교정받는다. AI 교정 설정이 꺼져 있어도 받을 수 있다(이번만). 요청하면 AI가 바로 맡아 기록 상세의 aiCorrecting이 true가 되고, 끝나면 교정 도착 알림이 온다. 실패하면 AI 교정 실패 알림·팝업으로 알린다. 하루 횟수는 나만 보기 자동 교정·예약 AI 교정과 합쳐 3번이고, 실패해도 센다(AI 서비스 오류로 실패한 것만 세지 않는다).")
	@ApiResponse(responseCode = "200", description = "요청 성공")
	@ApiResponse(responseCode = "400", description = "오늘 횟수를 다 씀 (CORRECTION_AI_DAILY_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 내 기록이 아님 (DIARY_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "이미 교정이 끝남 (CORRECTION_ALREADY_COMPLETED), 사람이나 AI가 교정 중 (CORRECTION_ALREADY_CLAIMED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "AI 교정 설정이 없음 (AI_CORRECTION_UNAVAILABLE), 오늘 서비스 전체 AI 교정 한도를 다 씀 (CORRECTION_AI_SERVICE_DAILY_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/diaries/{diaryId}/ai-correction")
	public BaseResponse<Void> createAiCorrection(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long diaryId
	) {
		aiCorrectionService.requestAiCorrection(authUser.userId(), diaryId);
		return BaseResponse.ok("AI 교정을 요청했습니다.");
	}

	@Operation(summary = "오늘 AI 교정 횟수", description = "오늘 AI 교정 횟수를 다 썼는지 조회한다. 보내기 화면에서 나만 보기를 고를 때 \"하루에 가능한 AI 교정 횟수를 다 썼어요\" 안내를 보여 줄지 정한다. 날짜는 한국 시간 자정에 바뀐다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping("/users/me/ai-correction-quota")
	public BaseResponse<AiCorrectionQuotaFindResponse> readAiCorrectionQuota(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("오늘 AI 교정 횟수를 조회했습니다.", aiCorrectionService.findTodayQuota(authUser.userId()));
	}

}
