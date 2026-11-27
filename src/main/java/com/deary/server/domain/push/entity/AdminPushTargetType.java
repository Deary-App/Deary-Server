package com.deary.server.domain.push.entity;

/**
 * 운영자 푸시를 받을 사람. 어느 경우든 정지된 사용자와 제외 목록의 사용자는 빠진다.
 */
public enum AdminPushTargetType {

	/** 푸시 토큰이 있는 모든 사용자 */
	ALL,
	/** 지정한 사용자 ID들 */
	USERS,
	/** 지정한 그룹의 멤버 */
	GROUP

}
