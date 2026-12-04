package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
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
		return new Card(id, "テスト", listId, null, 0, Instant.EPOCH, Instant.EPOCH);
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

	private void verifyNoMoreRepositoryCalls() {
		org.mockito.Mockito.verifyNoMoreInteractions(cardRepository);
	}
}
