package com.deary.server.domain.push.service;

import com.deary.server.domain.push.entity.PushLanguage;

/**
 * 알림 종류별 제목·본문. {name}은 상대 닉네임이며, 닉네임이 없으면 이름 없는 문구를 쓴다. {group}은 그룹 이름이다.
 */
enum PushMessage {

	CORRECTION_COMPLETED(
			new Text("교정이 도착했어요", "{name} 님이 내 일기를 고쳐 줬어요. 지금 확인해 보세요.", "누군가 내 일기를 고쳐 줬어요. 지금 확인해 보세요."),
			new Text("添削が届きました", "{name}さんがあなたの日記を添削してくれました。さっそく見てみましょう。", "あなたの日記に添削が届きました。さっそく見てみましょう。"),
			new Text("Your correction has arrived", "{name} corrected your diary. Take a look!", "Someone corrected your diary. Take a look!")),
	CORRECTION_THANKED(
			new Text("고마워요가 도착했어요", "{name} 님이 내 교정에 고마워요를 보냈어요.", "내 교정에 고마워요가 도착했어요."),
			new Text("ありがとうが届きました", "{name}さんがあなたの添削にありがとうを送りました。", "あなたの添削にありがとうが届きました。"),
			new Text("You got a thank-you", "{name} sent thanks for your correction.", "Someone sent thanks for your correction.")),
	COMMENT_CREATED(
			new Text("댓글이 달렸어요", "{name} 님이 내 기록에 댓글을 남겼어요.", "내 기록에 댓글이 달렸어요."),
			new Text("コメントが届きました", "{name}さんがあなたの日記にコメントしました。", "あなたの日記にコメントが届きました。"),
			new Text("New comment", "{name} commented on your diary.", "Someone commented on your diary.")),
	COMMENT_REPLIED(
			new Text("답글이 달렸어요", "{name} 님이 내 댓글에 답글을 남겼어요.", "내 댓글에 답글이 달렸어요."),
			new Text("返信が届きました", "{name}さんがあなたのコメントに返信しました。", "あなたのコメントに返信が届きました。"),
			new Text("New reply", "{name} replied to your comment.", "Someone replied to your comment.")),
	GROUP_DIARY_CREATED(
			new Text("그룹에 새 기록이 올라왔어요", "{name} 님이 {group} 그룹에 기록을 올렸어요.", "{group} 그룹에 새 기록이 올라왔어요."),
			new Text("グループに新しい日記が届きました", "{name}さんが{group}グループに日記を投稿しました。", "{group}グループに新しい日記が投稿されました。"),
			new Text("New diary in your group", "{name} posted a diary in {group}.", "A new diary was posted in {group}.")),
	AI_NUDGE(
			new Text("교정이 아직 없어요", "AI에게 먼저 받아 볼까요?", "AI에게 먼저 받아 볼까요?"),
			new Text("まだ添削がありません", "AIに先に添削してもらいませんか？", "AIに先に添削してもらいませんか？"),
			new Text("No corrections yet", "Want AI to correct it first?", "Want AI to correct it first?")),
	AI_CORRECTION_FAILED(
			new Text("AI 교정이 실패했어요", "잠시 후 다시 시도해 주세요", "잠시 후 다시 시도해 주세요"),
			new Text("AI添削に失敗しました", "しばらくしてからもう一度お試しください", "しばらくしてからもう一度お試しください"),
			new Text("AI correction failed", "Please try again in a moment.", "Please try again in a moment."));

	private final Text ko;
	private final Text ja;
	private final Text en;

	PushMessage(Text ko, Text ja, Text en) {
		this.ko = ko;
		this.ja = ja;
		this.en = en;
	}

	String title(PushLanguage language) {
		return text(language).title();
	}

	String body(PushLanguage language, String name) {
		return body(language, name, null);
	}

	String body(PushLanguage language, String name, String groupName) {
		Text text = text(language);
		String body = name == null || name.isBlank() ? text.anonymousBody() : text.body().replace("{name}", name);
		return groupName == null ? body : body.replace("{group}", groupName);
	}

	private Text text(PushLanguage language) {
		return switch (language) {
			case KO -> ko;
			case JA -> ja;
			case EN -> en;
		};
	}

	private record Text(String title, String body, String anonymousBody) {
	}

}
