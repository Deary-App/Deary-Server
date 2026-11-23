package com.deary.server.domain.group.controller;

import com.deary.server.domain.group.dto.response.AppLinkFindResponse;
import com.deary.server.domain.group.service.GroupInviteLinkService;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 초대 링크를 여는 공개 경로. 앱 API가 아니라 iOS와 브라우저가 부르므로 공통 응답 형식을 쓰지 않고 Swagger에도 넣지 않는다.
 */
@Hidden
@RestController
@RequiredArgsConstructor
public class GroupInviteLinkController {

	private final GroupInviteLinkService groupInviteLinkService;

	@GetMapping(value = "/.well-known/apple-app-site-association", produces = MediaType.APPLICATION_JSON_VALUE)
	public AppLinkFindResponse readAppLink() {
		return groupInviteLinkService.findAppLink();
	}

	@GetMapping(value = "/g/{inviteCode}", produces = MediaType.TEXT_HTML_VALUE)
	public String readGroupInvitePage(@PathVariable String inviteCode) {
		return groupInviteLinkService.findInvitePage(inviteCode);
	}

}
