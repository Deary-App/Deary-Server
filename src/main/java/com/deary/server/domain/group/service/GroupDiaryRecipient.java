package com.deary.server.domain.group.service;

/**
 * 그룹 새 기록 알림을 받을 사람. 여러 그룹에 함께 있으면 한 번만 나오고, 알림을 켜 둔 그룹이 있으면 그 그룹으로 정한다.
 *
 * @param diaryNotification 이 사람이 기록이 공개된 그룹 중 하나라도 새 기록 푸시를 켜 두었는지
 */
public record GroupDiaryRecipient(
		Long userId,
		Long groupId,
		String groupName,
		boolean diaryNotification
) {
}
