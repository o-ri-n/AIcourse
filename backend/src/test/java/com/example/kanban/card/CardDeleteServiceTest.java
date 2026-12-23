package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * 削除(delete)の Service の単体テスト。Repository だけをモックにするため、DB は使わない。
 * 仕様は API_DESIGN.md の「11」を参照する。
 */
class CardDeleteServiceTest {

	private final CardRepository cardRepository = mock(CardRepository.class);
	private final CardService cardService = new CardService(cardRepository);

	@Test
	void deleteCompletesWhenRepositoryDeletedTheCard() {
		when(cardRepository.delete(5)).thenReturn(true);

		assertThatCode(() -> cardService.delete(5)).doesNotThrowAnyException();

		verify(cardRepository).delete(5);
		verifyNoMoreInteractions(cardRepository);
	}

	@Test
	void deleteThrows404WhenNoCardWasDeleted() {
		when(cardRepository.delete(5)).thenReturn(false);

		assertThatThrownBy(() -> cardService.delete(5))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
	}
}
