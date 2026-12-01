package com.example.kanban.card;

import java.time.Instant;
import java.time.LocalDate;

/**
 * カード1件分のデータ。項目は API_DESIGN.md の「4. カードの項目」に対応する。
 * dueDate は、期限なしの場合に null になる。
 */
public record Card(
		long id,
		String title,
		String listId,
		LocalDate dueDate,
		int position,
		Instant createdAt,
		Instant updatedAt) {
}
