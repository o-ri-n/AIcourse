package com.example.kanban.card;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * PUT /api/cards/{id} のリクエストの本文。仕様は API_DESIGN.md の「10.2」を参照。
 * <p>
 * CreateCardRequest と同じ理由で、5項目とも Object で受け取り、文字列以外を 400 にする。
 * 定義にない項目(id、position など)は、無視する。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateCardRequest(Object title, Object description, Object dueDate, Object priority, Object listId) {

	public String titleAsString() {
		return asString(title);
	}

	public String descriptionAsString() {
		return asString(description);
	}

	/** dueDate を文字列で返す。省略と null は null(期限なし)。 */
	public String dueDateAsString() {
		return asString(dueDate);
	}

	public String priorityAsString() {
		return asString(priority);
	}

	public String listIdAsString() {
		return asString(listId);
	}

	/** 省略と null は null。文字列以外(数値、真偽値、配列、オブジェクト)は 400。 */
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
