package com.example.kanban.card;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

/**
 * DELETE /api/cards/{id} の Controller のテスト(Service をモックにする)。DB は使わない。
 * 確認するのは、204(本文なし)、Service に渡る id、Service の例外の伝わり方、整数でない id の 400。
 * DB を使う確認は CardDeleteEmptyDatabaseTest で行う。
 */
@WebMvcTest(CardController.class)
class CardDeleteControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CardService cardService;

	@Test
	void deleteReturns204WithoutBody() throws Exception {
		mockMvc.perform(delete("/api/cards/9"))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));

		verify(cardService).delete(9);
	}

	@Test
	void deleteReturns404WhenServiceReportsMissingCard() throws Exception {
		doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND)).when(cardService).delete(999);

		mockMvc.perform(delete("/api/cards/999"))
				.andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@ValueSource(strings = { "abc", "1.5", "9223372036854775808" })
	void deleteWithNonIntegerIdReturns400WithoutCallingService(String id) throws Exception {
		mockMvc.perform(delete("/api/cards/" + id))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(cardService);
	}
}
