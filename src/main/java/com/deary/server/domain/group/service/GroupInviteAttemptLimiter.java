package com.deary.server.domain.group.service;

import com.deary.server.domain.group.exception.GroupErrorCode;
import com.deary.server.global.exception.CustomException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 그룹 코드를 아무거나 넣어 맞히는 시도를 막는다. 사람마다 정한 시간 동안 틀린 횟수를 세고, 넘으면 429로 거절한다.
 * 서버 메모리에 두므로 서버마다 따로 세고, 서버를 다시 켜면 초기화된다.
 */
@Component
@RequiredArgsConstructor
public class GroupInviteAttemptLimiter {

	private final GroupProperties properties;
	private final Map<Long, Deque<Instant>> failures = new ConcurrentHashMap<>();

	public void checkAllowed(Long userId) {
		Deque<Instant> attempts = failures.get(userId);
		if (attempts == null) {
			return;
		}
		synchronized (attempts) {
			prune(attempts, Instant.now());
			if (attempts.size() >= properties.inviteAttemptLimit()) {
				throw new CustomException(GroupErrorCode.TOO_MANY_INVITE_ATTEMPTS);
			}
		}
	}

	public void recordFailure(Long userId) {
		Deque<Instant> attempts = failures.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
		synchronized (attempts) {
			Instant now = Instant.now();
			prune(attempts, now);
			attempts.addLast(now);
		}
	}

	private void prune(Deque<Instant> attempts, Instant now) {
		Instant since = now.minus(properties.inviteAttemptWindow());
		while (!attempts.isEmpty() && attempts.peekFirst().isBefore(since)) {
			attempts.pollFirst();
		}
	}

}
