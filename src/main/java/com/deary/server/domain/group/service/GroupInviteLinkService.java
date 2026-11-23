package com.deary.server.domain.group.service;

import com.deary.server.domain.group.dto.response.AppLinkFindResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * 초대 링크({@code group.invite-url-base} + 그룹 코드)를 누른 사람에게 앱을 열어 준다.
 * 앱이 있으면 iOS가 앱 연결 파일을 보고 바로 앱을 열고, 앱이 없거나 링크가 브라우저에서 열리면 안내 페이지를 보여 준다.
 * 안내 페이지는 그룹을 조회하지 않는다. 그룹 이름 확인과 들어가기는 앱이 로그인한 뒤 한다.
 */
@Service
public class GroupInviteLinkService {

	private static final String INVITE_PATH = "/g/*";
	private static final Pattern INVITE_CODE = Pattern.compile("[A-Z0-9]{4,16}");
	private static final String APP_STORE_URL = "https://apps.apple.com/app/id";

	private final GroupProperties groupProperties;
	private final String invitePageTemplate;

	public GroupInviteLinkService(GroupProperties groupProperties) {
		this.groupProperties = groupProperties;
		this.invitePageTemplate = loadInvitePageTemplate();
	}

	public AppLinkFindResponse findAppLink() {
		return AppLinkFindResponse.of(groupProperties.iosAppId(), INVITE_PATH);
	}

	/**
	 * 형식이 맞지 않는 코드는 넣지 않고, 페이지가 "링크를 다시 확인해 주세요"를 보여 준다.
	 */
	public String findInvitePage(String inviteCode) {
		String code = inviteCode == null ? "" : inviteCode.strip().toUpperCase(Locale.ROOT);
		String safeCode = INVITE_CODE.matcher(code).matches() ? code : "";
		return invitePageTemplate
				.replace("__INVITE_CODE__", safeCode)
				.replace("__APP_SCHEME__", HtmlUtils.htmlEscape(groupProperties.appScheme()))
				.replace("__APP_STORE_ID__", HtmlUtils.htmlEscape(groupProperties.appStoreId()))
				.replace("__APP_STORE_URL__", HtmlUtils.htmlEscape(APP_STORE_URL + groupProperties.appStoreId()));
	}

	private static String loadInvitePageTemplate() {
		try {
			return new ClassPathResource("group/invite-page.html").getContentAsString(StandardCharsets.UTF_8);
		} catch (IOException exception) {
			throw new UncheckedIOException("초대 안내 페이지를 읽지 못했습니다.", exception);
		}
	}

}
