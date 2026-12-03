package com.deary.server.domain.notification.controller;

import com.deary.server.domain.notification.dto.response.NotificationFindAllResponse;
import com.deary.server.domain.notification.dto.response.NotificationUnreadCountFindResponse;
import com.deary.server.domain.notification.service.NotificationService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import com.deary.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Notification", description = "홈 알림함")
@Validated
@RestController
@RequestMapping("/api/v1/users/me/notifications")
@RequiredArgsConstructor
public class NotificationController {

	private final NotificationService notificationService;

	@Operation(summary = "알림함",
			description = "내 알림을 최신순으로 조회한다. 서비스 푸시 알림(교정 도착·고마워요·댓글·AI 교정 실패·AI 안내)과 운영자 공지·광고가 모두 쌓이고, 푸시를 꺼 둔 종류도 쌓인다."
					+ "서로 차단한 사람이 일으킨 알림과 숨겨진 댓글의 알림은 빠진다. 90일이 지난 알림은 지워진다. "
					+ "응답의 nextCursor를 다음 요청 cursor로 보낸다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "400", description = "size 범위 오류 (COMMON_INVALID_INPUT)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping
	public BaseResponse<NotificationFindAllResponse> readAllNotification(
			@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "size는 1 이상이어야 합니다.") @Max(value = 50, message = "size는 50 이하여야 합니다.") int size
	) {
		return BaseResponse.ok("알림을 조회했습니다.", notificationService.findAllNotification(authUser.userId(), cursor, size));
	}

	@Operation(summary = "안 읽은 알림 수", description = "홈 알림 뱃지용. 알림함 목록과 같은 조건으로 센다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping("/unread-count")
	public BaseResponse<NotificationUnreadCountFindResponse> readUnreadCount(@AuthenticationPrincipal AuthUser authUser) {
		return BaseResponse.ok("안 읽은 알림 수를 조회했습니다.", notificationService.findUnreadCount(authUser.userId()));
	}

	@Operation(summary = "알림 읽음", description = "알림 하나를 읽음으로 바꾼다. 이미 읽었어도 성공으로 응답한다.")
	@ApiResponse(responseCode = "200", description = "변경 성공")
	@ApiResponse(responseCode = "404", description = "없거나 내 알림이 아님 (NOTIFICATION_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PatchMapping("/{notificationId}/read")
	public BaseResponse<Void> updateNotificationRead(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long notificationId
	) {
		notificationService.modifyNotificationRead(authUser.userId(), notificationId);
		return BaseResponse.ok("알림을 읽음으로 바꿨습니다.");
	}

	@Operation(summary = "알림 모두 읽음", description = "내 알림을 모두 읽음으로 바꾼다.")
	@ApiResponse(responseCode = "200", description = "변경 성공")
	@PatchMapping("/read-all")
	public BaseResponse<Void> updateAllNotificationRead(@AuthenticationPrincipal AuthUser authUser) {
		notificationService.modifyAllNotificationRead(authUser.userId());
		return BaseResponse.ok("알림을 모두 읽음으로 바꿨습니다.");
	}

}
