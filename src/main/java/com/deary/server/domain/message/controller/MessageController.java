package com.deary.server.domain.message.controller;

import com.deary.server.domain.message.dto.request.MessageSaveRequest;
import com.deary.server.domain.message.dto.response.MessageFindAllResponse;
import com.deary.server.domain.message.dto.response.MessageThreadFindAllResponse;
import com.deary.server.domain.message.service.MessageService;
import com.deary.server.global.exception.dto.ErrorDto;
import com.deary.server.global.response.BaseResponse;
import com.deary.server.global.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Message", description = "쪽지")
@Validated
@RestController
@RequestMapping("/api/v1/users/me/messages")
@RequiredArgsConstructor
public class MessageController {

	private final MessageService messageService;

	@Operation(summary = "쪽지함", description = "쪽지를 주고받은 상대마다 한 줄(봉투 하나)로, 마지막 쪽지가 최신인 상대부터 조회한다. unreadCount가 1 이상이면 새 쪽지, 아니고 lastSentByMe가 true면 답장 기다리는 중, 그 밖에는 마지막 날짜와 messageCount를 보여 준다. 서로 차단했거나 정지된 상대, 숨겨진 받은 쪽지와 내가 신고한 쪽지는 빠진다. 응답의 nextCursor를 다음 요청 cursor로 보낸다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@GetMapping
	public BaseResponse<MessageThreadFindAllResponse> readAllMessageThread(
			@AuthenticationPrincipal AuthUser authUser,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "size는 1 이상이어야 합니다.") @Max(value = 50, message = "size는 50 이하여야 합니다.") int size
	) {
		return BaseResponse.ok("쪽지함을 조회했습니다.", messageService.findAllMessageThread(authUser.userId(), cursor, size));
	}

	@Operation(summary = "상대와 주고받은 쪽지", description = "한 상대와 주고받은 쪽지를 최신순으로 조회하고, 지금 보낼 수 있는지(sendStatus)와 오늘 더 보낼 수 있는 수(remainingCount)를 함께 내려준다. 주고받은 적이 없어도 조회할 수 있어 쪽지 쓰기 화면에도 쓴다. 숨겨진 받은 쪽지와 내가 신고한 쪽지는 빠진다. 읽음 처리는 PATCH /users/me/messages/{userId}/read로 따로 한다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "400", description = "나와의 쪽지 (MESSAGE_SELF)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 정지된 사용자, 차단 관계 (MESSAGE_USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/{userId}")
	public BaseResponse<MessageFindAllResponse> readAllMessage(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long userId,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "size는 1 이상이어야 합니다.") @Max(value = 50, message = "size는 50 이하여야 합니다.") int size
	) {
		return BaseResponse.ok("쪽지를 조회했습니다.", messageService.findAllMessage(authUser.userId(), userId, cursor, size));
	}

	@Operation(summary = "쪽지 보내기", description = "상대에게 쪽지를 보낸다(300자, 글자만). 상대가 보낸 쪽지에 답장하거나, 교류(사람 교정을 주고받음, 서로의 기록에 좋아요, 답글로 이야기함 중 하나)가 있는 사람에게 처음 1통을 보낼 수 있고, 처음 보낸 쪽지는 답장이 올 때까지 더 보낼 수 없다. 모든 상대에게 보낸 쪽지와 답장을 합쳐 하루(한국시간) 3통까지다. 받는 사람에게 쪽지 알림이 가고, 푸시에는 내용을 넣지 않는다.")
	@ApiResponse(responseCode = "201", description = "보내기 성공. 보낸 쪽지 반환")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT), 나에게 보냄 (MESSAGE_SELF), 답장 기다리는 중 (MESSAGE_WAITING_REPLY), 오늘 3통을 다 보냄 (MESSAGE_DAILY_LIMIT_EXCEEDED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "403", description = "교류가 없는 사람 (MESSAGE_NO_INTERACTION)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "회원가입 정보 없음 (PROFILE_NOT_FOUND), 없거나 정지된 사용자, 차단 관계 (MESSAGE_USER_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/{userId}")
	public ResponseEntity<BaseResponse<MessageFindAllResponse.MessageItem>> createMessage(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long userId,
			@Valid @RequestBody MessageSaveRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.of(HttpStatus.CREATED, "쪽지를 보냈습니다.",
				messageService.generateMessage(authUser.userId(), userId, request)));
	}

	@Operation(summary = "쪽지 읽음", description = "한 상대에게 받은 쪽지를 모두 읽음으로 바꾼다(봉투를 열었을 때). 읽을 쪽지가 없어도 성공이다.")
	@ApiResponse(responseCode = "200", description = "읽음 처리 성공")
	@PatchMapping("/{userId}/read")
	public BaseResponse<Void> updateAllMessageRead(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long userId) {
		messageService.modifyAllMessageRead(authUser.userId(), userId);
		return BaseResponse.ok("쪽지를 읽음으로 바꿨습니다.");
	}

}
