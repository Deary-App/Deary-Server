package com.deary.server.domain.diary.dto.request;

import com.deary.server.domain.diary.entity.DiaryPhotoShape;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record DiarySaveRequest(
		@NotBlank(message = "제목을 입력해 주세요.")
		@Size(max = 80, message = "제목은 80자 이내로 입력해 주세요.")
		String title,

		@NotBlank(message = "본문을 입력해 주세요.")
		@Size(max = 2000, message = "본문은 2000자 이내로 입력해 주세요.")
		String content,

		@NotNull(message = "사진을 한 장 이상 붙여 주세요.")
		@Size(min = 1, max = 3, message = "사진은 1~3장 붙여 주세요.")
		List<@Valid @NotNull Photo> photos,

		@Schema(description = "전체 공개 여부. 비우면 true. groupIds와 함께 고를 수 있고, false이면서 groupIds가 비어 있으면 나만 보기(보내자마자 AI가 교정, 하루 3번 안에서)")
		Boolean isPublic,

		@Schema(description = "공개할 그룹 ID(내가 멤버인 그룹). 비우면 그룹 공개 없음")
		@Size(max = 10, message = "그룹은 10개까지 고를 수 있어요.")
		List<@NotNull Long> groupIds
) {

	public boolean publicOrDefault() {
		return isPublic == null || isPublic;
	}

	public List<Long> groupIdsOrEmpty() {
		return groupIds == null ? List.of() : groupIds;
	}

	public record Photo(
			@NotBlank(message = "사진 경로를 입력해 주세요.")
			String path,

			@NotNull(message = "사진 위치를 입력해 주세요.")
			@DecimalMin(value = "0.0", message = "사진 위치는 0~1 사이여야 합니다.")
			@DecimalMax(value = "1.0", message = "사진 위치는 0~1 사이여야 합니다.")
			Double positionX,

			@NotNull(message = "사진 위치를 입력해 주세요.")
			@DecimalMin(value = "0.0", message = "사진 위치는 0~1 사이여야 합니다.")
			@DecimalMax(value = "1.0", message = "사진 위치는 0~1 사이여야 합니다.")
			Double positionY,

			@NotNull(message = "사진 크기를 입력해 주세요.")
			@Positive(message = "사진 크기는 0보다 커야 합니다.")
			@DecimalMax(value = "10.0", message = "사진 크기가 너무 큽니다.")
			Double scale,

			@NotNull(message = "사진 회전을 입력해 주세요.")
			@DecimalMin(value = "-360.0", message = "사진 회전은 -360~360도 사이여야 합니다.")
			@DecimalMax(value = "360.0", message = "사진 회전은 -360~360도 사이여야 합니다.")
			Double rotation,

			@Schema(description = "쓸 때 고른 모양 (ROUNDED: 둥근 정사각형, SQUARE: 각진 정사각형, CIRCLE: 동그라미, PORTRAIT: 세로 3:4, LANDSCAPE: 가로 4:3, HEART: 하트). 보내지 않으면 null로 저장하고, 여섯 값이 아니면 400 (COMMON_INVALID_REQUEST_BODY)")
			DiaryPhotoShape shape
	) {
	}

}
