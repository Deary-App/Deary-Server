package com.deary.server.domain.report.service;

import com.deary.server.domain.report.client.ModerationProperties;
import com.deary.server.domain.report.client.ModerationReviewClient;
import com.deary.server.domain.report.client.OpenAiModerationClient;
import com.deary.server.domain.report.entity.ReportReason;
import com.deary.server.domain.report.entity.ReportTargetType;
import com.deary.server.domain.report.service.ReportModerationService.AutoModerationTarget;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 올라온 글·사진을 OpenAI Moderation으로 검사해, 숨김 분류에 걸리면 자동으로 숨기고 신고함에 올린다.
 * 외부 API 호출 중에는 트랜잭션을 잡지 않는다. 검사에 실패하면 숨기지 않고 넘어간다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutoModerationService {

	private static final int DETAIL_MAX_LENGTH = 500;
	private static final String SEXUAL = "sexual";

	private final OpenAiModerationClient moderationClient;
	private final ModerationProperties moderationProperties;
	private final ReportModerationService reportModerationService;
	private final ModerationReviewClient moderationReviewClient;

	public void moderate(ReportTargetType targetType, Long targetId) {
		if (!moderationClient.configured()) {
			return;
		}
		try {
			Optional<AutoModerationTarget> target = reportModerationService.findAutoModerationTarget(targetType, targetId);
			if (target.isEmpty()) {
				return;
			}
			CheckResult result = check(kindOf(targetType), target.get());
			if (result.hits().isEmpty()) {
				return;
			}
			reportModerationService.registerAutoReport(targetType, targetId, toReason(result.hits().keySet()),
					detail(result));
			log.info("자동 검수 숨김 targetType={} targetId={} categories={}", targetType, targetId, result.hits().keySet());
		} catch (RuntimeException exception) {
			log.warn("자동 검수 실패 targetType={} targetId={} error={}", targetType, targetId,
					exception.getClass().getSimpleName());
		}
	}

	/**
	 * 닉네임을 검사해 걸리면 숨기지 않고 신고함 대기 목록에 올린다.
	 */
	public void moderateNickname(Long userId) {
		if (!moderationClient.configured()) {
			return;
		}
		try {
			Optional<String> nickname = reportModerationService.findNickname(userId);
			if (nickname.isEmpty() || nickname.get().isBlank()) {
				return;
			}
			CheckResult result = check("nickname", new AutoModerationTarget(nickname.get(), List.of()));
			if (result.hits().isEmpty()) {
				return;
			}
			reportModerationService.registerAutoNicknameReport(userId, toReason(result.hits().keySet()),
					cut("AI 자동 검수(닉네임 \"" + nickname.get() + "\"): " + scores(result.hits()) + reviewNote(result)));
			log.info("자동 검수 닉네임 신고 userId={} categories={}", userId, result.hits().keySet());
		} catch (RuntimeException exception) {
			log.warn("자동 검수 실패 targetType=NICKNAME userId={} error={}", userId,
					exception.getClass().getSimpleName());
		}
	}

	/**
	 * 그룹 이름·그룹 AI(이름·말투·사진)를 검사해 걸리면 숨기지 않고 신고함 대기 목록에 올린다.
	 */
	public void moderateGroup(Long groupId) {
		if (!moderationClient.configured()) {
			return;
		}
		try {
			Optional<AutoModerationTarget> target = reportModerationService.findAutoModerationTarget(ReportTargetType.GROUP, groupId);
			if (target.isEmpty()) {
				return;
			}
			CheckResult result = check(kindOf(ReportTargetType.GROUP), target.get());
			if (result.hits().isEmpty()) {
				return;
			}
			reportModerationService.registerAutoGroupReport(groupId, toReason(result.hits().keySet()), detail(result));
			log.info("자동 검수 그룹 신고 groupId={} categories={}", groupId, result.hits().keySet());
		} catch (RuntimeException exception) {
			log.warn("자동 검수 실패 targetType=GROUP groupId={} error={}", groupId, exception.getClass().getSimpleName());
		}
	}

	/**
	 * 내 AI(이름·직접 입력 말투·사진)를 검사해 걸리면 숨기지 않고 신고함 대기 목록에 올린다.
	 */
	public void moderateAiProfile(Long userId) {
		if (!moderationClient.configured()) {
			return;
		}
		try {
			Optional<AutoModerationTarget> target = reportModerationService.findAutoModerationTarget(
					ReportTargetType.AI_PROFILE, userId);
			if (target.isEmpty()) {
				return;
			}
			CheckResult result = check(kindOf(ReportTargetType.AI_PROFILE), target.get());
			if (result.hits().isEmpty()) {
				return;
			}
			reportModerationService.registerAutoAiProfileReport(userId, toReason(result.hits().keySet()),
					detail(result));
			log.info("자동 검수 AI 프로필 신고 userId={} categories={}", userId, result.hits().keySet());
		} catch (RuntimeException exception) {
			log.warn("자동 검수 실패 targetType=AI_PROFILE userId={} error={}", userId,
					exception.getClass().getSimpleName());
		}
	}

	// 숨김 분류에 걸린 분류와 가장 높은 점수. 글과 사진 중 하나라도 걸리면 숨긴다.
	// 글이 걸리면 AI가 서비스 기준으로 한 번 더 판단해, 숨기지 않아도 된다고 하면 글에서 걸린 분류는 뺀다.
	// 재판단이 꺼져 있거나 실패하면 걸린 대로 처리한다. 사진은 재판단하지 않는다.
	private CheckResult check(String kind, AutoModerationTarget target) {
		Map<String, Double> textHits = new LinkedHashMap<>();
		if (target.text() != null && !target.text().isBlank()) {
			collectHits(moderationClient.checkText(target.text()), textHits);
		}
		Map<String, Double> imageHits = new LinkedHashMap<>();
		target.imageUrls().forEach(url -> collectHits(moderationClient.checkImage(url), imageHits));
		String reviewNote = null;
		if (!textHits.isEmpty() && moderationReviewClient.available()) {
			try {
				ModerationReviewClient.Verdict verdict = moderationReviewClient.review(kind, target.text(), textHits.keySet());
				reviewNote = (verdict.hide() ? "AI 재판단: 숨김" : "AI 재판단: 통과")
						+ (verdict.reason().isBlank() ? "" : " (" + verdict.reason() + ")");
				if (!verdict.hide()) {
					log.info("자동 검수 AI 재판단 통과 kind={} categories={}", kind, textHits.keySet());
					textHits.clear();
				}
			} catch (RuntimeException exception) {
				reviewNote = "AI 재판단 실패";
				log.warn("자동 검수 AI 재판단 실패 kind={} error={}", kind, exception.getClass().getSimpleName());
			}
		}
		Map<String, Double> hits = new LinkedHashMap<>(textHits);
		imageHits.forEach((category, score) -> hits.merge(category, score, Math::max));
		return new CheckResult(hits, reviewNote);
	}

	private void collectHits(OpenAiModerationClient.Result result, Map<String, Double> hits) {
		List<String> hideCategories = moderationProperties.hideCategories() == null
				? List.of() : moderationProperties.hideCategories();
		Set<String> categories = new LinkedHashSet<>(result.flaggedCategories());
		result.scores().forEach((category, score) -> {
			if (category.startsWith(SEXUAL) && score >= moderationProperties.sexualScoreThreshold()) {
				categories.add(category);
			}
		});
		categories.stream()
				.filter(hideCategories::contains)
				.forEach(category -> hits.merge(category, result.scores().getOrDefault(category, 0.0), Math::max));
	}

	// AI 재판단에 문맥으로 주는 글의 종류
	private String kindOf(ReportTargetType targetType) {
		return switch (targetType) {
			case DIARY -> "diary";
			case CORRECTION -> "correction of someone else's diary";
			case COMMENT -> "comment on a diary";
			case GROUP -> "group name and group AI profile";
			case AI_PROFILE -> "user's AI profile name and tone";
			case BIO -> "user's profile bio";
			default -> "user text";
		};
	}

	private ReportReason toReason(Set<String> categories) {
		if (categories.stream().anyMatch(category -> category.startsWith(SEXUAL))) {
			return ReportReason.SEXUAL;
		}
		if (categories.stream().anyMatch(category -> category.startsWith("harassment") || category.startsWith("hate"))) {
			return ReportReason.ABUSE;
		}
		return ReportReason.OTHER;
	}

	private String detail(CheckResult result) {
		return cut("AI 자동 검수: " + scores(result.hits()) + reviewNote(result));
	}

	private String reviewNote(CheckResult result) {
		return result.reviewNote() == null ? "" : " · " + result.reviewNote();
	}

	private String scores(Map<String, Double> hits) {
		return hits.entrySet().stream()
				.map(entry -> "%s %.2f".formatted(entry.getKey(), entry.getValue()))
				.collect(Collectors.joining(", "));
	}

	private String cut(String detail) {
		return detail.length() > DETAIL_MAX_LENGTH ? detail.substring(0, DETAIL_MAX_LENGTH) : detail;
	}

	/**
	 * @param hits 숨김 분류에 걸린 분류와 가장 높은 점수. 비어 있으면 숨기지 않는다
	 * @param reviewNote 신고함 상세에 남길 AI 재판단 결과. 재판단하지 않았으면 null
	 */
	private record CheckResult(
			Map<String, Double> hits,
			String reviewNote
	) {
	}

}
