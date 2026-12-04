package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controller のテスト(Service をモックにする)。DB のデータは使わず、変更もしない。
 *
 * <p>このクラスは、HTTP のパラメータを Controller が正しく受け取り、Service に渡すことだけを確認する。
 * Service は偽物なので、<b>listId の検証(400 にする処理)は確認していない</b>。
 * 検証は CardServiceTest と、DB を使う API のテストで確認する。
 * ここでの 400 は、Service が 400 を投げたと仮定した場合に、HTTP が 400 になることの確認である。
 */
@WebMvcTest(CardController.class)
class CardApiEmptyListTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CardService cardService;

	// ---- カードが0件の場合 ----

	@Test
	void returnsEmptyArrayWhenThereAreNoCards() throws Exception {
		when(cardService.findAll(isNull())).thenReturn(List.of());

		mockMvc.perform(get("/api/cards"))
				.andExpect(status().isOk())
				.andExpect(content().string("[]"));

		verify(cardService).findAll(isNull());
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void returnsEmptyArrayForValidListIdWithNoCards() throws Exception {
		when(cardService.findAll(List.of("doing"))).thenReturn(List.of());

		mockMvc.perform(get("/api/cards?listId=doing"))
				.andExpect(status().isOk())
				.andExpect(content().string("[]"));

		verify(cardService).findAll(List.of("doing"));
		verifyNoMoreInteractions(cardService);
	}

	// ---- パラメータの受け取り(Service に何が渡るか) ----

	@Test
	void passesNullWhenListIdIsNotGiven() throws Exception {
		mockMvc.perform(get("/api/cards")).andExpect(status().isOk());

		verify(cardService).findAll(isNull());
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesSingleListId() throws Exception {
		mockMvc.perform(get("/api/cards?listId=todo")).andExpect(status().isOk());

		verify(cardService).findAll(List.of("todo"));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesEmptyStringForEmptyListId() throws Exception {
		mockMvc.perform(get("/api/cards?listId=")).andExpect(status().isOk());

		verify(cardService).findAll(List.of(""));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	@SuppressWarnings("unchecked")
	void passesSingleEmptyElementForListIdWithoutEqualsSign() throws Exception {
		// "?listId"(= なし)。MockMvc は値を null として渡す(実際のサーバーでは空文字になる想定で、
		// 実通信で確認する)。ここでは「要素が1つの一覧として Service に渡り、有効な値ではない」ことだけを確認する。
		// null や空文字を 400 にする検証は Service の役割で、CardServiceTest で確認する。
		mockMvc.perform(get(URI.create("/api/cards?listId"))).andExpect(status().isOk());

		ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
		verify(cardService).findAll(captor.capture());
		verifyNoMoreInteractions(cardService);
		assertThat(captor.getValue()).hasSize(1);
		assertThat(captor.getValue().get(0)).isIn((String) null, "");
	}

	@Test
	void passesLeadingSpaceAsIs() throws Exception {
		mockMvc.perform(get(URI.create("/api/cards?listId=%20todo"))).andExpect(status().isOk());

		verify(cardService).findAll(List.of(" todo"));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesTrailingSpaceAsIs() throws Exception {
		mockMvc.perform(get(URI.create("/api/cards?listId=todo%20"))).andExpect(status().isOk());

		verify(cardService).findAll(List.of("todo "));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesUppercaseAsIs() throws Exception {
		mockMvc.perform(get("/api/cards?listId=TODO")).andExpect(status().isOk());

		verify(cardService).findAll(List.of("TODO"));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesDifferentValuesAsMultipleElements() throws Exception {
		mockMvc.perform(get("/api/cards?listId=todo&listId=doing")).andExpect(status().isOk());

		verify(cardService).findAll(List.of("todo", "doing"));
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesSameValueRepeatedAsMultipleElements() throws Exception {
		mockMvc.perform(get("/api/cards?listId=todo&listId=todo")).andExpect(status().isOk());

		verify(cardService).findAll(List.of("todo", "todo"));
		verifyNoMoreInteractions(cardService);
	}

	// ---- 未知のクエリパラメータは無視する ----

	@Test
	void ignoresUnknownQueryParameterWhenListIdIsNotGiven() throws Exception {
		mockMvc.perform(get("/api/cards?foo=1")).andExpect(status().isOk());

		verify(cardService).findAll(isNull());
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void ignoresUnknownQueryParameterWithListId() throws Exception {
		mockMvc.perform(get("/api/cards?foo=1&listId=done&bar=2")).andExpect(status().isOk());

		verify(cardService).findAll(List.of("done"));
		verifyNoMoreInteractions(cardService);
	}

	// ---- Service が 400 を投げた場合、HTTP も 400 になる(検証そのものは確認しない) ----

	@Test
	void returns400WhenServiceThrowsBadRequest() throws Exception {
		when(cardService.findAll(List.of("abc")))
				.thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST));

		mockMvc.perform(get("/api/cards?listId=abc"))
				.andExpect(status().isBadRequest());

		verify(cardService).findAll(List.of("abc"));
		verifyNoMoreInteractions(cardService);
	}
}
