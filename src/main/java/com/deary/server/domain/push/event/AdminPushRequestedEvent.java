package com.deary.server.domain.push.event;

/**
 * 운영자 푸시 기록을 저장했다. 커밋된 뒤 따로 대상 기기에 보낸다.
 */
public record AdminPushRequestedEvent(
		Long notificationId
) {
}
