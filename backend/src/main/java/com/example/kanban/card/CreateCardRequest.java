package com.example.kanban.card;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * POST /api/cards のリクエストの本文。仕様は API_DESIGN.md の「9」を参照。
 * <p>
 * 3項目とも Object で受け取る。String で受け取ると、Jackson が数値や真偽値を文字列に自動変換するため、
 * 文字列以外の値を見分けられない。Object で受け取り、{@link #asString} で文字列以外を 400 にする。
 * この方法は、この型の中だけで完結し、既存の GET に影響する Jackson の共通設定は変更しない。
 * <p>
 * 定義にない項目(id、position など)は、無視する。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateCardRequest(Object title, Object listId, Object dueDate) {

	/** title を文字列で返す。省略と null は null。文字列以外(数値、真偽値、配列、オブジェクト)は 400。 */
	public String titleAsString() {
		return asString(title);
	}

	/** listId を文字列で返す。省略と null は null。文字列以外は 400。 */
	public String listIdAsString() {
		return asString(listId);
	}

	/** dueDate を文字列で返す。省略と null は null(期限なし)。文字列以外は 400。 */
	public String dueDateAsString() {
		return asString(dueDate);
	}

	private static String asString(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof String text) {
			return text;
		}
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
	}
}
