package com.example.kanban.card;

import java.math.BigInteger;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * PUT /api/cards/{id}/position のリクエストの本文。仕様は API_DESIGN.md の「10.3」を参照。
 * position は、その列を表示順に並べたときの、0 始まりのインデックス。
 * <p>
 * Object で受け取り、整数以外(文字列、小数、真偽値など)は null として扱う(Service が 400 にする)。
 * long の範囲を超える整数は、順序のチェックの結果(負数は 400、大きすぎる値は上限超過の 400)が変わらない値に丸める。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MoveCardRequest(Object position) {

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
}
