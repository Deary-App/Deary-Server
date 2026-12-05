package com.deary.server.domain.notification.controller;

import com.deary.server.domain.notification.dto.request.NotificationSettingModifyRequest;
import com.deary.server.domain.notification.dto.response.NotificationSettingFindResponse;
import com.deary.server.domain.notification.service.NotificationSettingService;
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

@Tag(name = "Notification", description = "홈 알림함")
@RestController
@RequestMapping("/api/v1/users/me/notification-settings")
@RequiredArgsConstructor
public class NotificationSettingController {

	private final NotificationSettingService notificationSettingService;

	@Operation(summary = "알림 설정", description = "알림 종류별 푸시 수신 여부를 조회한다. 저장한 적이 없으면 모두 true다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping
	public BaseResponse<NotificationSettingFindResponse> readNotificationSetting(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("알림 설정을 조회했습니다.", notificationSettingService.findNotificationSetting(authUser.userId()));
	}

	@Operation(summary = "알림 설정 변경",
			description = "알림 종류별 푸시 수신 여부를 한 번에 저장한다. 꺼도 알림함에는 쌓이고 푸시만 보내지 않는다. "
					+ "고마워요는 교정 설정을 따른다. 쪽지(message)는 쪽지 도착 푸시다. 그룹 새 기록(groupDiary)은 전체 설정이고, 그룹마다 정한 설정(PUT /groups/{groupId}/notification-setting)도 켜져 있어야 푸시한다. 광고성 알림은 약관 동의(ADVERTISING)로 따로 관리한다.")
	@ApiResponse(responseCode = "200", description = "변경 성공")
	@ApiResponse(responseCode = "400", description = "설정 값 누락 (COMMON_INVALID_INPUT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "409", description = "같은 요청이 동시에 처리됨 (COMMON_CONFLICT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping
	public BaseResponse<NotificationSettingFindResponse> updateNotificationSetting(
			@AuthenticationPrincipal AuthUser authUser,
			@Valid @RequestBody NotificationSettingModifyRequest request
	) {
		return BaseResponse.ok("알림 설정을 저장했습니다.",
				notificationSettingService.modifyNotificationSetting(authUser.userId(), request));
	}

}
