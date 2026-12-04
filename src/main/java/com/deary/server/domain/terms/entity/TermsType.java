package com.deary.server.domain.terms.entity;

/**
 * 약관 종류. 선언 순서가 약관 목록에 보이는 순서다(필수 약관 → AI 교정 → 앱 이용 기록 → 광고성 정보 알림).
 */
public enum TermsType {

	SERVICE,
	PRIVACY,
	AGE_OVER_14,
	AI_CORRECTION,
	MARKETING,
	ADVERTISING

}
