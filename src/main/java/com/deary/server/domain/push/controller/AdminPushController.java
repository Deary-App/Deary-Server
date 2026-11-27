package com.deary.server.domain.push.controller;

import com.deary.server.domain.push.dto.request.AdminPushExclusionSaveRequest;
import com.deary.server.domain.push.dto.request.AdminPushSaveRequest;
import com.deary.server.domain.push.dto.response.AdminPushExclusionFindAllResponse;
import com.deary.server.domain.push.dto.response.AdminPushFindAllResponse;
import com.deary.server.domain.push.dto.response.AdminPushFindResponse;
import com.deary.server.domain.push.dto.response.AdminPushPreviewFindResponse;
import com.deary.server.domain.push.service.AdminPushService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Push", description = "운영자 푸시 직접 발송과 제외 목록. 앱 토큰 대신 X-Admin-Key 헤더로 인증한다")
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@ApiResponse(responseCode = "401", description = "운영자 키가 없거나 틀림 (COMMON_UNAUTHORIZED)",
		content = @Content(schema = @Schema(implementation = ErrorDto.class)))
public class AdminPushController {

	private final AdminPushService adminPushService;

	@Operation(summary = "운영자 푸시 미리보기",
			description = "보낼 내용으로 받을 사람·기기 수(언어별)와 실제로 보낼 문구를 확인한다. 저장하거나 보내지 않는다."
					+ " 정지된 사용자와 제외 목록의 사용자는 빠지고, 광고성 알림은 광고성 정보 알림(ADVERTISING)에 동의한 사람만 센다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT, COMMON_INVALID_REQUEST_BODY), 받을 사람 없음 (PUSH_ADMIN_TARGET_REQUIRED),"
			+ " 같은 언어 문구 중복 (PUSH_ADMIN_DUPLICATE_LANGUAGE), 광고성 알림 야간 (PUSH_ADMIN_ADVERTISING_NIGHT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "푸시 발송이 꺼져 있음 (PUSH_ADMIN_UNAVAILABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/push-notifications/preview")
	public BaseResponse<AdminPushPreviewFindResponse> readAdminPushPreview(@Valid @RequestBody AdminPushSaveRequest request) {
		return BaseResponse.ok("운영자 푸시 미리보기에 성공했습니다.", adminPushService.findAdminPushPreview(request));
	}

	@Operation(summary = "운영자 푸시 보내기",
			description = "발송 기록을 남기고 바로 응답한 뒤 따로 보낸다(status=SENDING). 결과는 발송 기록에서 확인한다."
					+ " 문구를 쓴 언어의 기기에만 보내고, 광고성 알림은 제목에 (광고)를, 본문 끝에 수신 거부 방법을 붙인다."
					+ " 알림 data는 type=ANNOUNCEMENT, notificationId, link(있을 때). 같은 requestKey로 다시 보내면 새로 보내지 않고 처음 기록을 돌려준다.")
	@ApiResponse(responseCode = "200", description = "접수 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT, COMMON_INVALID_REQUEST_BODY), 받을 사람 없음 (PUSH_ADMIN_TARGET_REQUIRED),"
			+ " 같은 언어 문구 중복 (PUSH_ADMIN_DUPLICATE_LANGUAGE), 광고성 알림 야간 (PUSH_ADMIN_ADVERTISING_NIGHT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "같은 요청이 동시에 처리됨 (COMMON_CONFLICT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "503", description = "푸시 발송이 꺼져 있음 (PUSH_ADMIN_UNAVAILABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/push-notifications")
	public BaseResponse<AdminPushFindResponse> createAdminPush(@Valid @RequestBody AdminPushSaveRequest request) {
		return BaseResponse.ok("운영자 푸시를 접수했습니다.", adminPushService.generateAdminPush(request));
	}

	@Operation(summary = "운영자 푸시 발송 기록", description = "최근 50건을 최신순으로 보여 준다. 문구는 입력한 그대로다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping("/push-notifications")
	public BaseResponse<AdminPushFindAllResponse> readAllAdminPush() {
		return BaseResponse.ok("운영자 푸시 발송 기록 조회에 성공했습니다.", adminPushService.findAllAdminPush());
	}

	@Operation(summary = "운영자 푸시 제외 목록", description = "운영자 푸시를 보내지 않을 사용자. 서비스 알림(교정 도착·댓글 등)에는 영향이 없다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping("/push-exclusions")
	public BaseResponse<AdminPushExclusionFindAllResponse> readAllAdminPushExclusion() {
		return BaseResponse.ok("운영자 푸시 제외 목록 조회에 성공했습니다.", adminPushService.findAllAdminPushExclusion());
	}

	@Operation(summary = "운영자 푸시 제외 추가", description = "사용자를 제외 목록에 넣는다. 이미 있으면 메모만 바꾼다.")
	@ApiResponse(responseCode = "200", description = "추가 성공")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없는 사용자 (USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "같은 요청이 동시에 처리됨 (COMMON_CONFLICT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping("/push-exclusions/{userId}")
	public BaseResponse<Void> updateAdminPushExclusion(
			@PathVariable Long userId,
			@Valid @RequestBody AdminPushExclusionSaveRequest request
	) {
		adminPushService.registerAdminPushExclusion(userId, request);
		return BaseResponse.ok("운영자 푸시 제외 목록에 추가했습니다.");
	}

	@Operation(summary = "운영자 푸시 제외 해제", description = "제외 목록에서 뺀다. 목록에 없어도 성공으로 응답한다.")
	@ApiResponse(responseCode = "200", description = "해제 성공")
	@DeleteMapping("/push-exclusions/{userId}")
	public BaseResponse<Void> deleteAdminPushExclusion(@PathVariable Long userId) {
		adminPushService.removeAdminPushExclusion(userId);
		return BaseResponse.ok("운영자 푸시 제외 목록에서 뺐습니다.");
	}

}
