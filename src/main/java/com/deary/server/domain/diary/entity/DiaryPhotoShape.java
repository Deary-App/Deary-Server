package com.deary.server.domain.diary.entity;

/**
 * 일기 사진을 쓸 때 고른 모양. 사진 파일은 앱이 비율에 맞게 잘라 올리고, 모양 틀은 앱이 씌운다.
 */
public enum DiaryPhotoShape {

	/** 둥근 정사각형 (1:1) */
	ROUNDED,
	/** 각진 정사각형 (1:1) */
	SQUARE,
	/** 동그라미 (1:1) */
	CIRCLE,
	/** 세로 3:4 */
	PORTRAIT,
	/** 가로 4:3 */
	LANDSCAPE,
	/** 하트 (1:1) */
	HEART

}
