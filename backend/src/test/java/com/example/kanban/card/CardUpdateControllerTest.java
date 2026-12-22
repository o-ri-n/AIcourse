package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

/**
 * PUT /api/cards/{id} と PUT /api/cards/{id}/position の Controller のテスト(Service をモックにする)。
 * DB は使わない。確認するのは、HTTP の受け取り(型、本文、Content-Type)、200、Service に渡る値、Service の例外の伝わり方。
 * 値の検証は CardUpdateServiceTest、DB を使う確認は CardUpdateEmptyDatabaseTest で行う。
 */
@WebMvcTest(CardController.class)
class CardUpdateControllerTest {

	private static final String VALID_JSON = """
			{"title":"レポートを書く","description":"第3章まで","dueDate":"2026-12-31","priority":"high","listId":"doing"}
			""";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CardService cardService;

	private static Card updatedCard(long id) {
		Instant now = Instant.parse("2026-12-21T07:00:00.123456Z");
		return new Card(id, "レポートを書く", "doing", LocalDate.of(2026, 12, 31), 0, "第3章まで", "high", now, now);
	}

	private ResultActions putJson(String url, String body) throws Exception {
		return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	// ---- PUT /api/cards/{id} ----

	@Test
	void updateReturns200WithNineFieldCard() throws Exception {
		when(cardService.update(9, "レポートを書く", "第3章まで", "2026-12-31", "high", "doing"))
				.thenReturn(updatedCard(9));

		String body = putJson("/api/cards/9", VALID_JSON)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(9))
				.andExpect(jsonPath("$.description").value("第3章まで"))
				.andExpect(jsonPath("$.priority").value("high"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		Map<String, Object> card = JsonPath.read(body, "$");
		assertThat(card).containsOnlyKeys("id", "title", "listId", "dueDate", "position", "description", "priority",
				"createdAt", "updatedAt");
	}

	@Test
	void updateIgnoresUnknownFieldsAndPassesNullsForMissing() throws Exception {
		when(cardService.update(anyLong(), any(), any(), any(), any(), any())).thenReturn(updatedCard(1));

		putJson("/api/cards/1", "{\"id\":99,\"position\":5,\"foo\":1}").andExpect(status().isOk());

		verify(cardService).update(1, null, null, null, null, null);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"title\":1,\"description\":\"\",\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":true,\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"dueDate\":20261231,\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"priority\":[],\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"priority\":\"low\",\"listId\":{}}",
			"{broken", "", "[]" })
	void updateReturns400ForNonStringOrBrokenBody(String body) throws Exception {
		putJson("/api/cards/1", body).andExpect(status().isBadRequest());
		verifyNoInteractions(cardService);
	}

	@Test
	void updateReturns400ForNonIntegerId() throws Exception {
		putJson("/api/cards/abc", VALID_JSON).andExpect(status().isBadRequest());
		verifyNoInteractions(cardService);
	}

	@Test
	void updateReturns415ForNonJsonContentType() throws Exception {
		mockMvc.perform(put("/api/cards/1").contentType(MediaType.TEXT_PLAIN).content(VALID_JSON))
				.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(cardService);
	}

	@Test
	void updatePropagatesServiceStatus() throws Exception {
		when(cardService.update(anyLong(), any(), any(), any(), any(), any()))
				.thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

		putJson("/api/cards/99", VALID_JSON).andExpect(status().isNotFound());
	}

	// ---- PUT /api/cards/{id}/position ----

	@Test
	void moveReturns200AndPassesPosition() throws Exception {
		when(cardService.move(7, 2L)).thenReturn(updatedCard(7));

		putJson("/api/cards/7/position", "{\"position\":2}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(7));
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"position\":null}", "{\"position\":\"2\"}", "{\"position\":1.5}",
			"{\"position\":true}", "{\"position\":[1]}" })
	void movePassesNullForMissingOrNonInteger(String body) throws Exception {
		when(cardService.move(anyLong(), isNull())).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST));

		putJson("/api/cards/7/position", body).andExpect(status().isBadRequest());

		verify(cardService).move(7, null);
	}

	@Test
	void movePassesNegativeAndHugeIntegers() throws Exception {
		when(cardService.move(anyLong(), any())).thenReturn(updatedCard(7));

		putJson("/api/cards/7/position", "{\"position\":-3}").andExpect(status().isOk());
		putJson("/api/cards/7/position", "{\"position\":99999999999999999999999}").andExpect(status().isOk());

		verify(cardService).move(7, -3L);
		verify(cardService).move(7, Long.MAX_VALUE);
	}

	@Test
	void moveReturns400ForBrokenBodyAndNonIntegerId() throws Exception {
		putJson("/api/cards/7/position", "{broken").andExpect(status().isBadRequest());
		putJson("/api/cards/abc/position", "{\"position\":0}").andExpect(status().isBadRequest());
		verifyNoInteractions(cardService);
	}

	@Test
	void moveReturns415ForNonJsonContentType() throws Exception {
		mockMvc.perform(put("/api/cards/7/position").contentType(MediaType.TEXT_PLAIN).content("{\"position\":0}"))
				.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(cardService);
	}

	// ---- PUT /api/cards/{id}/position: listId(Issue #17) ----

	@Test
	void moveWithListIdCallsThreeArgServiceOnly() throws Exception {
		when(cardService.move(7, 0L, "doing")).thenReturn(updatedCard(7));

		putJson("/api/cards/7/position", "{\"position\":0,\"listId\":\"doing\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(7));

		verify(cardService).move(7, 0L, "doing");
		verify(cardService, never()).move(anyLong(), any()); // 2 引数の move は呼ばない
	}

	@Test
	void moveWithoutListIdCallsTwoArgServiceOnly() throws Exception {
		when(cardService.move(7, 1L)).thenReturn(updatedCard(7));

		putJson("/api/cards/7/position", "{\"position\":1,\"foo\":\"bar\"}").andExpect(status().isOk());

		verify(cardService).move(7, 1L);
		verify(cardService, never()).move(anyLong(), any(), any()); // 省略は、従来の 2 引数のまま
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"position\":0,\"listId\":null}", "{\"position\":0,\"listId\":1}",
			"{\"position\":0,\"listId\":1.5}", "{\"position\":0,\"listId\":true}",
			"{\"position\":0,\"listId\":[\"doing\"]}", "{\"position\":0,\"listId\":{\"a\":1}}",
			"{\"listId\":null}" })
	void moveReturns400ForNullOrNonStringListIdWithoutCallingService(String body) throws Exception {
		putJson("/api/cards/7/position", body).andExpect(status().isBadRequest());

		verifyNoInteractions(cardService); // 省略とみなして、同じ列の中の移動をすることはない
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "TODO", " todo", "todo ", "unknown" })
	void moveWithStringListIdPassesItToTheServiceWhichRejectsInvalidValues(String listId) throws Exception {
		when(cardService.move(anyLong(), any(), anyString()))
				.thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST));

		putJson("/api/cards/7/position", "{\"position\":0,\"listId\":\"" + listId + "\"}")
				.andExpect(status().isBadRequest());

		verify(cardService).move(7, 0L, listId);
	}

	@ParameterizedTest
	@ValueSource(strings = { "[]", "\"doing\"", "123", "null" })
	void moveReturns400ForBodyThatIsNotAnObject(String body) throws Exception {
		putJson("/api/cards/7/position", body).andExpect(status().isBadRequest());

		verifyNoInteractions(cardService);
	}
}
