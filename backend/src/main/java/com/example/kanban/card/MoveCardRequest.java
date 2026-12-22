package com.example.kanban.card;

import java.math.BigInteger;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * PUT /api/cards/{id}/position のリクエストの本文。仕様は API_DESIGN.md の「10.3」を参照。
 * position は、移動先の列を表示順に並べたときの、0 始まりのインデックス。
 * listId(任意)は、別の列へ移動するときの移動先の列(Issue #17)。
 * <p>
 * 本文を Map で受け取る。listId は、キーの有無で「省略」と「明示的な null」を区別するため(record の項目では、
 * 欠落と null の両方が null になり、区別できない)。
 * position は Object のまま扱い、整数以外(文字列、小数、真偽値など)は null として扱う(Service が 400 にする)。
 * long の範囲を超える整数は、順序のチェックの結果(負数は 400、大きすぎる値は上限超過の 400)が変わらない値に丸める。
 * 定義にない項目は、無視する。
 */
public final class MoveCardRequest {

	private final Object position;
	private final boolean listIdPresent;
	private final Object listId;

	/** 本文の JSON のオブジェクトを、そのまま受け取る。オブジェクト以外(配列、文字列など)は、Jackson が 400 にする。 */
	@JsonCreator(mode = JsonCreator.Mode.DELEGATING)
	public MoveCardRequest(Map<String, Object> body) {
		this.position = body.get("position");
		this.listIdPresent = body.containsKey("listId");
		this.listId = body.get("listId");
	}

	/** position を整数で返す。欠落、null、整数以外は null。 */
	public Long positionAsLong() {
		if (position instanceof Integer || position instanceof Long) {
			return ((Number) position).longValue();
		}
		if (position instanceof BigInteger big) {
			return big.signum() < 0 ? -1L : Long.MAX_VALUE;
		}
		return null;
	}

	/**
	 * listId を返す。キーがない(省略)場合だけ、空を返す。
	 * 文字列の場合は、その値を返す(値が todo / doing / done かどうかは、Service が確認する)。
	 * 明示的な null と、文字列以外(数値、真偽値、配列、オブジェクト)は、省略とみなさず、400 にする。
	 */
	public Optional<String> listIdOrAbsent() {
		if (!listIdPresent) {
			return Optional.empty();
		}
		if (listId instanceof String text) {
			return Optional.of(text);
		}
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
	}
}
