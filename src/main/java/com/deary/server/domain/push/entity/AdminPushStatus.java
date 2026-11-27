package com.deary.server.domain.push.entity;

public enum AdminPushStatus {

	/** 기록을 남기고 보내는 중 */
	SENDING,
	/** 보내기를 마쳤다. 일부 기기가 실패했을 수 있으며 결과 수로 확인한다 */
	SENT,
	/** 보내는 도중 예상하지 못한 오류로 멈췄다 */
	FAILED

}
