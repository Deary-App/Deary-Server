package com.deary.server.domain.push.service;

import com.deary.server.domain.push.entity.PushLanguage;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 알림 종류별 제목·본문. {name}은 상대 닉네임, {group}은 그룹 이름, {content}는 댓글·답글 내용이다.
 * 닉네임이 없으면 이름 없는 제목·본문을 쓴다.
 */
enum PushMessage {

	CORRECTION_COMPLETED(
			new Text("교정이 도착했어요", "교정이 도착했어요", "{name}님이 내 기록을 교정했어요", "누군가 내 기록을 교정했어요"),
			new Text("添削が届きました", "添削が届きました", "{name}さんがあなたの日記を添削しました", "あなたの日記に添削が届きました"),
			new Text("Your correction has arrived", "Your correction has arrived", "{name} corrected your diary", "Someone corrected your diary")),
	CORRECTION_THANKED(
			new Text("고마워요가 도착했어요", "고마워요가 도착했어요", "{name} 님이 내 교정에 고마워요를 보냈어요.", "내 교정에 고마워요가 도착했어요."),
			new Text("ありがとうが届きました", "ありがとうが届きました", "{name}さんがあなたの添削にありがとうを送りました。", "あなたの添削にありがとうが届きました。"),
			new Text("You got a thank-you", "You got a thank-you", "{name} sent thanks for your correction.", "Someone sent thanks for your correction.")),
	COMMENT_CREATED(
			new Text("{name}님이 댓글을 달았어요", "댓글이 달렸어요", "{content}", "{content}"),
			new Text("{name}さんがコメントしました", "コメントが届きました", "{content}", "{content}"),
			new Text("{name} commented", "New comment", "{content}", "{content}")),
	COMMENT_REPLIED(
			new Text("{name}님이 답글을 달았어요", "답글이 달렸어요", "{content}", "{content}"),
			new Text("{name}さんが返信しました", "返信が届きました", "{content}", "{content}"),
			new Text("{name} replied", "New reply", "{content}", "{content}")),
	GROUP_DIARY_CREATED(
			new Text("{group}", "{group}", "{name}님이 새 기록을 썼어요", "새 기록이 올라왔어요"),
			new Text("{group}", "{group}", "{name}さんが新しい日記を書きました", "新しい日記が投稿されました"),
			new Text("{group}", "{group}", "{name} wrote a new diary", "A new diary was posted")),
	MESSAGE_RECEIVED(
			new Text("{name}님의 쪽지가 도착했어요", "쪽지가 도착했어요", "Deary에서 열어 보세요", "Deary에서 열어 보세요"),
			new Text("{name}さんから手紙が届きました", "手紙が届きました", "Dearyで開いてみてください", "Dearyで開いてみてください"),
			new Text("A message from {name} has arrived", "A message has arrived", "Open it in Deary", "Open it in Deary")),
	AI_NUDGE(
			new Text("교정이 아직 없어요", "교정이 아직 없어요", "AI에게 먼저 받아 볼까요?", "AI에게 먼저 받아 볼까요?"),
			new Text("まだ添削がありません", "まだ添削がありません", "AIに先に添削してもらいませんか？", "AIに先に添削してもらいませんか？"),
			new Text("No corrections yet", "No corrections yet", "Want AI to correct it first?", "Want AI to correct it first?")),
	AI_CORRECTION_FAILED(
			new Text("AI 교정이 실패했어요", "AI 교정이 실패했어요", "잠시 후 다시 시도해 주세요", "잠시 후 다시 시도해 주세요"),
			new Text("AI添削に失敗しました", "AI添削に失敗しました", "しばらくしてからもう一度お試しください", "しばらくしてからもう一度お試しください"),
			new Text("AI correction failed", "AI correction failed", "Please try again in a moment.", "Please try again in a moment."));

	private static final Pattern PLACEHOLDER = Pattern.compile("\\{(name|group|content)}");

	private final Text ko;
	private final Text ja;
	private final Text en;

	PushMessage(Text ko, Text ja, Text en) {
		this.ko = ko;
		this.ja = ja;
		this.en = en;
	}

	String title(PushLanguage language, String name, String groupName) {
		Text text = text(language);
		return fill(isBlank(name) ? text.anonymousTitle() : text.title(), name, groupName, null);
	}

	String body(PushLanguage language, String name, String groupName, String content) {
		Text text = text(language);
		return fill(isBlank(name) ? text.anonymousBody() : text.body(), name, groupName, content);
	}

	/**
	 * 자리표시자를 한 번에 바꾼다. 닉네임·그룹 이름·내용에 자리표시자 글자가 있어도 다시 바꾸지 않는다.
	 */
	private static String fill(String template, String name, String groupName, String content) {
		Matcher matcher = PLACEHOLDER.matcher(template);
		StringBuilder filled = new StringBuilder();
		while (matcher.find()) {
			String value = switch (matcher.group(1)) {
				case "name" -> name;
				case "group" -> groupName;
				default -> content;
			};
			matcher.appendReplacement(filled, Matcher.quoteReplacement(value == null ? "" : value));
		}
		matcher.appendTail(filled);
		return filled.toString();
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private Text text(PushLanguage language) {
		return switch (language) {
			case KO -> ko;
			case JA -> ja;
			case EN -> en;
		};
	}

	private record Text(String title, String anonymousTitle, String body, String anonymousBody) {
	}

}
