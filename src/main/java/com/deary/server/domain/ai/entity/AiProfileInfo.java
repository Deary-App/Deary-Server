package com.deary.server.domain.ai.entity;

public record AiProfileInfo(
		String name,
		String imagePath,
		AiTone tone,
		String customTone
) {
}
