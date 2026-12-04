package com.deary.server.domain.report.entity;

public enum ReportTargetType {
	DIARY,
	USER,
	CORRECTION,
	// 그룹 이름·그룹 AI(이름·사진·말투). 신고 대상 사용자는 그룹장
	GROUP,
	COMMENT,
	// 사용자의 AI(이름·사진·말투). targetId는 사용자 ID. 자동 검수로만 들어온다
	AI_PROFILE,
	// 프로필 자기소개. targetId는 사용자 ID. 자동 검수로만 들어온다
	BIO,
	// 받은 쪽지. 받은 사람만 신고할 수 있다
	MESSAGE
}
