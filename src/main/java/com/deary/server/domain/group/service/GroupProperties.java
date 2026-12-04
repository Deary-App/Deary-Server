package com.deary.server.domain.group.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param inviteUrlBase 초대 링크 앞부분. 그룹 코드를 붙여 공유 링크를 만든다
 * @param maxGroupsPerUser 사람마다 들어갈 수 있는 그룹 수
 * @param maxMembersPerGroup 그룹마다 들어갈 수 있는 사람 수(그룹장 포함)
 * @param inviteAttemptLimit inviteAttemptWindow 동안 틀린 그룹 코드를 넣을 수 있는 횟수
 * @param inviteAttemptWindow 틀린 횟수를 세는 시간
 * @param iosAppId 초대 링크를 열 iOS 앱(Apple Team ID.번들 ID). 앱 연결 파일(apple-app-site-association)에 쓴다
 * @param appScheme 초대 안내 페이지의 "앱에서 열기" 버튼이 쓰는 앱 스킴
 * @param appStoreId App Store 앱 ID. 앱이 없을 때 초대 안내 페이지가 App Store로 보내고 Safari 앱 배너를 띄운다
 */
@ConfigurationProperties(prefix = "group")
public record GroupProperties(
		String inviteUrlBase,
		int maxGroupsPerUser,
		int maxMembersPerGroup,
		int inviteAttemptLimit,
		Duration inviteAttemptWindow,
		String iosAppId,
		String appScheme,
		String appStoreId
) {
}
