package com.deary.server.domain.report.entity;

public enum ReportTargetType {
	DIARY,
	USER,
	CORRECTION,
	// 그룹 이름·그룹 AI(이름·사진·말투). 신고 대상 사용자는 그룹장
	GROUP,
	COMMENT
}
