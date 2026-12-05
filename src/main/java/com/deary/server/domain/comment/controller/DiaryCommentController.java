package com.deary.server.domain.comment.controller;

import com.deary.server.domain.comment.dto.request.DiaryCommentSaveRequest;
import com.deary.server.domain.comment.dto.response.DiaryCommentFindAllResponse;
import com.deary.server.domain.comment.service.DiaryCommentService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Comment", description = "기록 댓글")
@Validated
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class DiaryCommentController {

	private final DiaryCommentService diaryCommentService;

	@Operation(summary = "댓글 목록", description = "볼 수 있는 기록의 원댓글을 오래된 순으로 조회하고, 원댓글마다 답글(replies)을 오래된 순으로 붙인다. 서로 차단한 사람의 댓글, 숨겼거나 정지된 사람의 댓글(내 댓글 제외), 내가 신고한 댓글은 빠지고, 빠진 원댓글의 답글도 함께 빠진다. 단, 삭제·숨김·정지로 빠질 원댓글에 볼 수 있는 답글이 있으면 deleted=true 자리로 남긴다. 응답의 nextCursor(마지막 원댓글 ID)를 다음 요청 cursor로 보낸다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "400", description = "나만 보기 기록 (COMMENT_PRIVATE_DIARY)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 기록, 차단 관계, 내가 신고한 기록 (DIARY_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping("/diaries/{diaryId}/comments")
	public BaseResponse<DiaryCommentFindAllResponse> readAllDiaryComment(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long diaryId,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "size는 1 이상이어야 합니다.") @Max(value = 50, message = "size는 50 이하여야 합니다.") int size
	) {
		return BaseResponse.ok("댓글을 조회했습니다.", diaryCommentService.findAllDiaryComment(authUser.userId(), diaryId, cursor, size));
	}

	@Operation(summary = "댓글 달기", description = "볼 수 있는 기록에 댓글을 단다(200자). parentId를 보내면 그 원댓글의 답글이 되고, 답글에는 답글을 달 수 없다. 나만 보기 기록에는 달 수 없다. 기록 작성자에게 댓글 알림, 답글이면 원댓글 작성자에게 답글 알림이 가고(자기 댓글 제외, 겹치면 답글 알림 하나), 저장 뒤 자동 검수를 한다.")
	@ApiResponse(responseCode = "201", description = "작성 성공. 작성한 댓글 반환")
	@ApiResponse(responseCode = "400", description = "입력 오류 (COMMON_INVALID_INPUT), 나만 보기 기록 (COMMENT_PRIVATE_DIARY), 답글이거나 삭제된 댓글에 답글 (COMMENT_REPLY_NOT_ALLOWED)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 기록, 차단 관계, 내가 신고한 기록 (DIARY_NOT_FOUND), 이 기록에 없거나 볼 수 없는 원댓글 (COMMENT_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PostMapping("/diaries/{diaryId}/comments")
	public ResponseEntity<BaseResponse<DiaryCommentFindAllResponse.Comment>> createDiaryComment(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long diaryId,
			@Valid @RequestBody DiaryCommentSaveRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.of(HttpStatus.CREATED, "댓글을 달았습니다.",
				diaryCommentService.generateDiaryComment(authUser.userId(), diaryId, request)));
	}

	@Operation(summary = "댓글 삭제", description = "내 댓글이나 내 기록에 달린 댓글을 지운다. 답글이 있는 원댓글은 자리만 남기고(목록에서 deleted=true), 그 밖에는 완전히 지운다. 자리만 남은 원댓글의 마지막 답글을 지우면 원댓글 자리도 지운다. 남의 댓글은 신고(targetType COMMENT)·차단으로 처리한다.")
	@ApiResponse(responseCode = "200", description = "삭제 성공")
	@ApiResponse(responseCode = "403", description = "지울 수 없는 댓글 (COMMENT_NOT_REMOVABLE)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 이미 지운 댓글 (COMMENT_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@DeleteMapping("/comments/{commentId}")
	public BaseResponse<Void> deleteDiaryComment(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long commentId) {
		diaryCommentService.removeDiaryComment(authUser.userId(), commentId);
		return BaseResponse.ok("댓글을 삭제했습니다.");
	}

}
