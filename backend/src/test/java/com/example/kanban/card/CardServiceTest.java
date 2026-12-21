package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * CardService の単体テスト。本物の CardService の検証処理を通す。
 * Repository だけをモックにするため、DB は使わず、データも変更しない。
 */
class CardServiceTest {

	private final CardRepository cardRepository = mock(CardRepository.class);
	private final CardService cardService = new CardService(cardRepository);

	private static Card card(long id, String listId) {
		return new Card(id, "テスト", listId, null, 0, "", "medium", Instant.EPOCH, Instant.EPOCH);
	}

	// ---- 指定なし ----

	@Test
	void nullListIdsReturnsAllCards() {
		List<Card> all = List.of(card(1, "todo"), card(2, "done"));
		when(cardRepository.findAll()).thenReturn(all);

		assertThat(cardService.findAll(null)).isEqualTo(all);

		verify(cardRepository).findAll();
		verifyNoMoreRepositoryCalls();
	}

	// ---- 有効な値 ----

	@ParameterizedTest
	@ValueSource(strings = { "todo", "doing", "done" })
	void validListIdReturnsCardsOfThatColumn(String listId) {
		List<Card> cards = List.of(card(1, listId));
		when(cardRepository.findByListId(listId)).thenReturn(cards);

		assertThat(cardService.findAll(List.of(listId))).isEqualTo(cards);

		verify(cardRepository).findByListId(listId);
		verifyNoMoreRepositoryCalls();
	}

	@Test
	void validListIdWithNoCardsReturnsEmptyList() {
		when(cardRepository.findByListId("doing")).thenReturn(List.of());

		assertThat(cardService.findAll(List.of("doing"))).isEmpty();

		verify(cardRepository).findByListId("doing");
		verifyNoMoreRepositoryCalls();
	}

	// ---- 不正な値(400。Repository は呼ばれない) ----

	@Test
	void emptyListIsBadRequest() {
		assertBadRequest(List.of());
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc", "", "TODO", "Todo", "DOING", "Done", " todo", "todo ", " todo ", "\ttodo", "to do" })
	void invalidSingleValueIsBadRequest(String listId) {
		assertBadRequest(List.of(listId));
	}

	static List<List<String>> multipleValues() {
		return List.of(
				List.of("todo", "doing"), // 異なる値
				List.of("todo", "todo"), // 同じ値の繰り返し
				List.of("done", "done", "done"),
				List.of("todo", "abc"), // 有効な値と不正な値
				List.of("todo", ""));
	}

	@ParameterizedTest
	@MethodSource("multipleValues")
	void multipleValuesAreBadRequest(List<String> listIds) {
		assertBadRequest(listIds);
	}

	static List<List<String>> listsContainingNull() {
		// List.of は null を含められないため、Arrays.asList を使う
		return List.of(
				Arrays.asList((String) null), // [null]
				Arrays.asList(null, "todo"), // [null, "todo"]
				Arrays.asList("todo", null)); // ["todo", null]
	}

	@ParameterizedTest
	@MethodSource("listsContainingNull")
	void listContainingNullIsBadRequest(List<String> listIds) {
		assertBadRequest(listIds);
	}

	private void assertBadRequest(List<String> listIds) {
		assertThatThrownBy(() -> cardService.findAll(listIds))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	// ---- 1件取得の委譲 ----

	@Test
	void findByIdDelegatesToRepository() {
		Card found = card(7, "todo");
		when(cardRepository.findById(7L)).thenReturn(Optional.of(found));

		assertThat(cardService.findById(7L)).contains(found);

		verify(cardRepository).findById(7L);
		verifyNoMoreRepositoryCalls();
	}

	@Test
	void findByIdReturnsEmptyWhenNotFound() {
		when(cardRepository.findById(999L)).thenReturn(Optional.empty());

		assertThat(cardService.findById(999L)).isEmpty();

		verify(cardRepository).findById(999L);
		verifyNoMoreRepositoryCalls();
	}

	// ---- 登録(create)。正常な入力: Repository を1回だけ呼び、その結果を返す ----

	private static final String TITLE = "レポートを書く";

	@Test
	void createCallsRepositoryOnceAndReturnsItsResult() {
		Card saved = card(9, "todo");
		when(cardRepository.insert(TITLE, "todo", LocalDate.of(2026, 12, 31))).thenReturn(saved);

		assertThat(cardService.create(TITLE, "todo", "2026-12-31")).isSameAs(saved);

		verify(cardRepository, times(1)).insert(TITLE, "todo", LocalDate.of(2026, 12, 31));
		verifyNoMoreRepositoryCalls();
	}

	@ParameterizedTest
	@ValueSource(strings = { "todo", "doing", "done" })
	void createAcceptsEachValidListId(String listId) {
		Card saved = card(1, listId);
		when(cardRepository.insert(TITLE, listId, null)).thenReturn(saved);

		assertThat(cardService.create(TITLE, listId, null)).isSameAs(saved);

		verify(cardRepository, times(1)).insert(TITLE, listId, null);
		verifyNoMoreRepositoryCalls();
	}

	/** 前後の空白(半角・全角スペース、タブ、改行)を取り除いた title が、Repository に渡る。内部の空白は残す。 */
	static List<Arguments> titlesAndStrippedTitles() {
		return List.of(
				Arguments.of("  テスト  ", "テスト"), // 半角スペース
				Arguments.of("　テスト　", "テスト"), // 全角スペース
				Arguments.of(" 　 テスト 　 ", "テスト"), // 半角と全角の混在
				Arguments.of("\t\tテスト\n", "テスト"), // タブと改行
				Arguments.of("\r\nテスト\r\n", "テスト"),
				Arguments.of("テスト", "テスト"), // 空白がなければそのまま
				Arguments.of("前 後　内部", "前 後　内部")); // 内部の空白は残す
	}

	@ParameterizedTest
	@MethodSource("titlesAndStrippedTitles")
	void createPassesStrippedTitleToRepository(String title, String expected) {
		Card saved = card(1, "todo");
		when(cardRepository.insert(expected, "todo", null)).thenReturn(saved);

		assertThat(cardService.create(title, "todo", null)).isSameAs(saved);

		verify(cardRepository, times(1)).insert(expected, "todo", null);
		verifyNoMoreRepositoryCalls();
	}

	@Test
	void createAllowsSameTitleTwice() {
		when(cardRepository.insert(TITLE, "todo", null)).thenReturn(card(1, "todo"), card(2, "todo"));

		assertThat(cardService.create(TITLE, "todo", null).id()).isEqualTo(1);
		assertThat(cardService.create(TITLE, "todo", null).id()).isEqualTo(2);

		verify(cardRepository, times(2)).insert(TITLE, "todo", null);
		verifyNoMoreRepositoryCalls();
	}

	@Test
	void createHasNoTitleLengthLimit() {
		String longTitle = "あ".repeat(10_000);
		when(cardRepository.insert(longTitle, "todo", null)).thenReturn(card(1, "todo"));

		cardService.create(longTitle, "todo", null);

		verify(cardRepository, times(1)).insert(longTitle, "todo", null);
		verifyNoMoreRepositoryCalls();
	}

	// ---- 登録: title の不正(400。Repository は呼ばれない) ----

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {
			" ", "   ", // 半角スペースだけ
			"　", "　　", // 全角スペースだけ
			" 　 ", // 半角と全角
			"\t", "\n", "\r\n", "\t \n　" // タブ、改行など
	})
	void createRejectsBlankTitle(String title) {
		assertCreateBadRequest(title, "todo", null);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"\u0000", // NUL 文字だけ
			"\u0000テスト", // 先頭
			"テ\u0000スト", // 途中
			"テスト\u0000", // 末尾
			" \u0000 " // 空白に挟まれている
	})
	void createRejectsTitleContainingNul(String title) {
		assertCreateBadRequest(title, "todo", null);
	}

	// ---- 登録: listId の不正(400。Repository は呼ばれない) ----

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {
			"abc", "TODO", "Todo", "DOING", "Done", // 不明な値、大文字
			" todo", "todo ", " todo ", "\ttodo", "　todo", // 前後の空白
			"to do", "todo,doing" })
	void createRejectsInvalidListId(String listId) {
		assertCreateBadRequest(TITLE, listId, null);
	}

	// ---- 登録: dueDate ----

	@Test
	void createTreatsNullDueDateAsNoDueDate() {
		when(cardRepository.insert(TITLE, "todo", null)).thenReturn(card(1, "todo"));

		cardService.create(TITLE, "todo", null);

		verify(cardRepository, times(1)).insert(TITLE, "todo", null);
		verifyNoMoreRepositoryCalls();
	}

	/** 有効な日付。過去の日付、うるう日、年の境界(0001 は有効、9999 まで)を含む。 */
	static List<Arguments> validDueDates() {
		return List.of(
				Arguments.of("2026-12-31", LocalDate.of(2026, 12, 31)),
				Arguments.of("2000-01-01", LocalDate.of(2000, 1, 1)), // 過去
				Arguments.of("2024-02-29", LocalDate.of(2024, 2, 29)), // うるう日
				Arguments.of("0001-01-01", LocalDate.of(1, 1, 1)), // 年 0001 は有効
				Arguments.of("9999-12-31", LocalDate.of(9999, 12, 31)));
	}

	@ParameterizedTest
	@MethodSource("validDueDates")
	void createConvertsValidDueDateToLocalDate(String dueDate, LocalDate expected) {
		when(cardRepository.insert(TITLE, "todo", expected)).thenReturn(card(1, "todo"));

		cardService.create(TITLE, "todo", dueDate);

		verify(cardRepository, times(1)).insert(TITLE, "todo", expected);
		verifyNoMoreRepositoryCalls();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"", " ", // 空文字、空白
			"2026-12-31 ", " 2026-12-31", // 前後の空白
			"2026-12-1", "2026-1-01", "26-12-31", // 桁の不足
			"2026/12/31", "20261231", // 区切りの違い
			"2026-12-31T00:00:00", "2026-12-31 00:00", "2026-12-31T00:00:00Z", // 時刻付き
			"2026-02-30", "2026-02-29", "2025-04-31", // 実在しない日(2026 年はうるう年ではない)
			"2026-13-01", "2026-00-10", "2026-12-00", "2026-12-32", // 月・日の範囲外
			"0000-01-01", "0000-12-31", // 年 0000(PostgreSQL の DATE で扱えない)
			"10000-01-01", "+12345-01-01", "+2026-12-31", "-0001-01-01", // 年が5桁以上、符号付き
			"２０２６-１２-３１", // 全角数字
			"abc", "null", "今日" })
	void createRejectsInvalidDueDate(String dueDate) {
		assertCreateBadRequest(TITLE, "todo", dueDate);
	}

	@Test
	void createRejectsWhenAllInputsAreInvalid() {
		assertCreateBadRequest("", "abc", "2026-02-30");
	}

	/** 400(ResponseStatusException)になり、Repository を一切呼ばないことを確認する。 */
	private void assertCreateBadRequest(String title, String listId, String dueDate) {
		assertThatThrownBy(() -> cardService.create(title, listId, dueDate))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	private void verifyNoMoreRepositoryCalls() {
		org.mockito.Mockito.verifyNoMoreInteractions(cardRepository);
	}
}
