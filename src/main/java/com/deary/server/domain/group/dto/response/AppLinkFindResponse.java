package com.deary.server.domain.group.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * iOS 앱 연결 파일(apple-app-site-association). 이 파일에 적은 경로의 링크를 누르면 앱이 있을 때 브라우저 대신 앱이 열린다.
 * iOS 13 이상은 appIDs·components를, 그보다 낮은 버전은 appID·paths를 읽는다.
 */
public record AppLinkFindResponse(Applinks applinks) {

	public static AppLinkFindResponse of(String appId, String path) {
		return new AppLinkFindResponse(new Applinks(List.of(),
				List.of(new Detail(appId, List.of(appId), List.of(path), List.of(Map.of("/", path))))));
	}

	public record Applinks(List<String> apps, List<Detail> details) {
	}

	public record Detail(
			@JsonProperty("appID") String appId,
			@JsonProperty("appIDs") List<String> appIds,
			List<String> paths,
			List<Map<String, String>> components
	) {
	}

}
