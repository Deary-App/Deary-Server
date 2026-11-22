package com.deary.server.domain.group.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * 그룹 코드: 8자리 대문자·숫자. 직접 입력할 때 헷갈리는 0·O·1·I·L은 쓰지 않는다(31자, 약 8,500억 가지).
 */
@Component
public class GroupInviteCodeGenerator {

	private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
	private static final int LENGTH = 8;

	private final SecureRandom random = new SecureRandom();

	public String generate() {
		StringBuilder code = new StringBuilder(LENGTH);
		for (int i = 0; i < LENGTH; i++) {
			code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
		}
		return code.toString();
	}

}
