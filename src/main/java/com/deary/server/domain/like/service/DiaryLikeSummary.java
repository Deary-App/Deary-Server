package com.deary.server.domain.like.service;

/**
 * 기록 목록·상세에 붙이는 좋아요 정보.
 */
public record DiaryLikeSummary(
		long likeCount,
		boolean likedByMe
) {

	public static final DiaryLikeSummary NONE = new DiaryLikeSummary(0, false);

}
