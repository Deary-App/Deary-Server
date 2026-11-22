package com.deary.server.domain.user.service;

import com.deary.server.domain.auth.service.AppleTokenService;
import com.deary.server.domain.correction.service.CorrectionService;
import com.deary.server.domain.group.service.GroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WithdrawalService {

	private final AppleTokenService appleTokenService;
	private final CorrectionService correctionService;
	private final GroupService groupService;
	private final UserService userService;

	@Transactional
	public void handleWithdrawal(Long userId) {
		appleTokenService.removeAppleAuthorization(userId);
		correctionService.handleCorrectorWithdrawal(userId);
		groupService.handleMemberWithdrawal(userId);
		userService.removeUser(userId);
	}

}
