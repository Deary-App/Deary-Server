package com.deary.server.domain.diary.dto.response;

import com.deary.server.domain.diary.entity.DiaryPhoto;
import com.deary.server.domain.diary.entity.DiaryPhotoShape;
import io.swagger.v3.oas.annotations.media.Schema;

public record DiaryPhotoResponse(
		int sortOrder,
		String url,
		double positionX,
		double positionY,
		double scale,
		double rotation,
		@Schema(description = "쓸 때 고른 모양 (ROUNDED, SQUARE, CIRCLE, PORTRAIT, LANDSCAPE, HEART). 예전에 올린 사진은 null이고, 앱이 비율로 추측한다")
		DiaryPhotoShape shape
) {

	public static DiaryPhotoResponse of(DiaryPhoto photo, String url) {
		return new DiaryPhotoResponse(
				photo.getSortOrder(), url, photo.getPositionX(), photo.getPositionY(), photo.getScale(),
				photo.getRotation(), photo.getShape());
	}

}
