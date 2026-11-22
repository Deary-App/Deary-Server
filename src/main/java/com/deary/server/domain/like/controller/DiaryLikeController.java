package com.deary.server.domain.like.controller;

import com.deary.server.domain.like.dto.response.DiaryLikeFindAllResponse;
import com.deary.server.domain.like.dto.response.DiaryLikeModifyResponse;
import com.deary.server.domain.like.service.DiaryLikeService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Like", description = "기록 좋아요")
@Validated
@RestController
@RequestMapping("/api/v1/diaries/{diaryId}/likes")
@RequiredArgsConstructor
public class DiaryLikeController {

	private final DiaryLikeService diaryLikeService;

	@Operation(summary = "좋아요 누르기", description = "볼 수 있는 기록(전체 공개·내 그룹)에 좋아요를 누른다. 이미 눌렀으면 그대로 둔다. 나만 보기 기록에는 누를 수 없다. 알림은 보내지 않는다.")
	@ApiResponse(responseCode = "200", description = "처리 성공. 좋아요 상태와 수 반환")
	@ApiResponse(responseCode = "400", description = "나만 보기 기록 (LIKE_PRIVATE_DIARY)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 기록, 차단 관계, 내가 신고한 기록 (DIARY_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@PutMapping("/me")
	public BaseResponse<DiaryLikeModifyResponse> updateDiaryLike(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long diaryId) {
		return BaseResponse.ok("좋아요를 눌렀습니다.", diaryLikeService.modifyDiaryLike(authUser.userId(), diaryId, true));
	}

	@Operation(summary = "좋아요 취소", description = "누른 좋아요를 취소한다. 누르지 않았으면 그대로 둔다.")
	@ApiResponse(responseCode = "200", description = "처리 성공. 좋아요 상태와 수 반환")
	@ApiResponse(responseCode = "400", description = "나만 보기 기록 (LIKE_PRIVATE_DIARY)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 기록, 차단 관계, 내가 신고한 기록 (DIARY_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@DeleteMapping("/me")
	public BaseResponse<DiaryLikeModifyResponse> deleteDiaryLike(@AuthenticationPrincipal AuthUser authUser, @PathVariable Long diaryId) {
		return BaseResponse.ok("좋아요를 취소했습니다.", diaryLikeService.modifyDiaryLike(authUser.userId(), diaryId, false));
	}

	@Operation(summary = "좋아요 누른 사람", description = "내 기록에 좋아요를 누른 사람을 최근 순으로 조회한다. 작성자만 볼 수 있다. 서로 차단한 사람은 목록에서 빠지지만 좋아요 수에는 포함된다. 응답의 nextCursor를 다음 요청 cursor로 보낸다.")
	@ApiResponse(responseCode = "200", description = "조회 성공")
	@ApiResponse(responseCode = "403", description = "작성자가 아님 (LIKE_AUTHOR_ONLY)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@ApiResponse(responseCode = "404", description = "없거나 볼 수 없는 기록 (DIARY_NOT_FOUND)",
			content = @Content(schema = @Schema(implementation = ErrorDto.class)))
	@GetMapping
	public BaseResponse<DiaryLikeFindAllResponse> readAllDiaryLike(
			@AuthenticationPrincipal AuthUser authUser,
			@PathVariable Long diaryId,
			@RequestParam(required = false) Long cursor,
			@RequestParam(defaultValue = "20") @Min(value = 1, message = "size는 1 이상이어야 합니다.") @Max(value = 50, message = "size는 50 이하여야 합니다.") int size
	) {
		return BaseResponse.ok("좋아요 누른 사람을 조회했습니다.", diaryLikeService.findAllDiaryLike(authUser.userId(), diaryId, cursor, size));
	}

}
