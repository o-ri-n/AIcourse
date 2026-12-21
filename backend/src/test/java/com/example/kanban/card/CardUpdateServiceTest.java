package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * 更新(update、move)の Service の単体テスト。Repository だけをモックにするため、DB は使わない。
 * 仕様は API_DESIGN.md の「10」を参照する。
 */
class CardUpdateServiceTest {

	private final CardRepository cardRepository = mock(CardRepository.class);
	private final CardService cardService = new CardService(cardRepository);

	private static Card card(long id, String listId) {
		return new Card(id, "テスト", listId, null, 0, "", "medium", Instant.EPOCH, Instant.EPOCH);
	}

	private static void assertStatus(Throwable thrown, HttpStatus expected) {
		assertThat(thrown).isInstanceOf(ResponseStatusException.class);
		assertThat(((ResponseStatusException) thrown).getStatusCode()).isEqualTo(expected);
	}

	// ---- update: 正常 ----

	@Test
	void updateStripsTitleKeepsDescriptionAndPassesParsedValues() {
		Card saved = card(5, "doing");
		when(cardRepository.update(5, "新しい題", " 詳細 ", LocalDate.of(2026, 12, 31), "high", "doing"))
				.thenReturn(Optional.of(saved));

		Card result = cardService.update(5, "\u3000 新しい題\t", " 詳細 ", "2026-12-31", "high", "doing");

		assertThat(result).isSameAs(saved);
	}

	@Test
	void updateAcceptsEmptyDescriptionAndNullDueDate() {
		when(cardRepository.update(5, "題", "", null, "low", "todo")).thenReturn(Optional.of(card(5, "todo")));

		assertThat(cardService.update(5, "題", "", null, "low", "todo")).isNotNull();
	}

	// ---- update: 400(Repository を呼ばない) ----

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "   ", "\u3000", "\t\n", "a\u0000b" })
	void updateRejectsInvalidTitle(String title) {
		assertThatThrownBy(() -> cardService.update(5, title, "", null, "medium", "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "a\u0000b" })
	void updateRejectsInvalidDescription(String description) {
		assertThatThrownBy(() -> cardService.update(5, "題", description, null, "medium", "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "High", "HIGH", " high", "high ", "urgent" })
	void updateRejectsInvalidPriority(String priority) {
		assertThatThrownBy(() -> cardService.update(5, "題", "", null, priority, "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "TODO", " todo", "todo ", "abc" })
	void updateRejectsInvalidListId(String listId) {
		assertThatThrownBy(() -> cardService.update(5, "題", "", null, "medium", listId))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " 2026-12-31", "2026-12-1", "2026-02-30", "2026-12-31T00:00:00", "0000-01-01" })
	void updateRejectsInvalidDueDate(String dueDate) {
		assertThatThrownBy(() -> cardService.update(5, "題", "", dueDate, "medium", "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	// ---- update: 404 ----

	@Test
	void updateReturns404WhenCardDoesNotExist() {
		when(cardRepository.update(99, "題", "", null, "medium", "todo")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> cardService.update(99, "題", "", null, "medium", "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
	}

	@Test
	void updateChecksInputBeforeExistence() {
		// 不正な入力で、存在しない id: 400(Repository は呼ばない)
		assertThatThrownBy(() -> cardService.update(99, "", "", null, "medium", "todo"))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository);
	}

	// ---- move ----

	@Test
	void moveRejectsNullAndNegativeBeforeCheckingExistence() {
		assertThatThrownBy(() -> cardService.move(99, null))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		assertThatThrownBy(() -> cardService.move(99, -1L))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verifyNoInteractions(cardRepository); // 存在しない id でも、404 ではなく 400
	}

	@Test
	void moveReturns404WhenCardDoesNotExistEvenIfPositionIsTooLarge() {
		when(cardRepository.findById(99)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> cardService.move(99, 1000L))
				.satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
		verify(cardRepository).findById(99);
		verifyNoMoreInteractions(cardRepository); // 上限のチェックと移動には進まない
	}

	@Test
	void moveRejectsPositionAboveLastIndexOfTheColumn() {
		when(cardRepository.findById(5)).thenReturn(Optional.of(card(5, "doing")));
		when(cardRepository.countByListId("doing")).thenReturn(3);

		assertThatThrownBy(() -> cardService.move(5, 3L)) // 3 件なら、最大は 2
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		assertThatThrownBy(() -> cardService.move(5, Long.MAX_VALUE))
				.satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
		verify(cardRepository, org.mockito.Mockito.never()).move(org.mockito.ArgumentMatchers.anyLong(),
				org.mockito.ArgumentMatchers.anyInt());
	}

	@Test
	void moveAcceptsFirstAndLastIndex() {
		Card moved = card(5, "doing");
		when(cardRepository.findById(5)).thenReturn(Optional.of(moved));
		when(cardRepository.countByListId("doing")).thenReturn(3);
		when(cardRepository.move(5, 0)).thenReturn(Optional.of(moved));
		when(cardRepository.move(5, 2)).thenReturn(Optional.of(moved));

		assertThat(cardService.move(5, 0L)).isSameAs(moved);
		assertThat(cardService.move(5, 2L)).isSameAs(moved);
	}
}
