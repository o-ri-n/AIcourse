package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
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
 * POST /api/cards の Controller のテスト(Service をモックにする)。DB は使わず、データも変更しない。
 *
 * <p>確認すること: HTTP の受け取り(JSON の型、本文、Content-Type)、201 と Location、Service に渡る値。
 * Service は偽物なので、title、listId、dueDate の値の検証(空白、不明な値、日付など)は確認しない。
 * それらは CardServiceTest と、DB を使う CardApiTest で確認する。
 *
 * <p>MockMvc では、エラー処理への転送が行われず、エラーの本文が空になる場合がある。
 * そのため、ここではステータスだけを確認する。エラー応答の本文(4項目)は、実際の通信(curl.exe)で確認する。
 */
@WebMvcTest(CardController.class)
class CardCreateControllerTest {

	private static final String VALID_JSON =
			"{\"title\":\"レポートを書く\",\"listId\":\"todo\",\"dueDate\":\"2026-12-31\"}";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CardService cardService;

	/** Service が返す、登録済みのカード(値は説明用)。 */
	private static Card savedCard(long id) {
		Instant now = Instant.parse("2026-12-09T07:00:00.123456Z");
		return new Card(id, "レポートを書く", "todo", LocalDate.of(2026, 12, 31), 2, "", "medium", now, now);
	}

	private ResultActions postJson(String url, String body) throws Exception {
		return mockMvc.perform(post(URI.create(url)).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	// ---- 正常: 201、Location、本文 ----

	@Test
	void returns201WithLocationAndCardBody() throws Exception {
		when(cardService.create("レポートを書く", "todo", "2026-12-31")).thenReturn(savedCard(9));

		String body = postJson("/api/cards", VALID_JSON)
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", "http://localhost/api/cards/9"))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.id").value(9))
				.andExpect(jsonPath("$.title").value("レポートを書く"))
				.andExpect(jsonPath("$.listId").value("todo"))
				.andExpect(jsonPath("$.dueDate").value("2026-12-31"))
				.andExpect(jsonPath("$.position").value(2))
				.andExpect(jsonPath("$.createdAt").value("2026-12-09T07:00:00.123456Z"))
				.andExpect(jsonPath("$.updatedAt").value("2026-12-09T07:00:00.123456Z"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		// 本文は、カードの9項目だけ(Issue #15 で description、priority を追加)
		Map<String, Object> card = JsonPath.read(body, "$");
		assertThat(card).containsOnlyKeys("id", "title", "listId", "dueDate", "position", "description", "priority",
				"createdAt", "updatedAt");
		verify(cardService).create("レポートを書く", "todo", "2026-12-31");
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void locationIsAbsoluteUrlBuiltFromRequestWithoutQueryString() throws Exception {
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(15));

		postJson("/api/cards?foo=bar&x=1", VALID_JSON)
				.andExpect(status().isCreated())
				.andExpect(header().string("Location", "http://localhost/api/cards/15"));
	}

	@Test
	void acceptsJsonContentTypeWithCharset() throws Exception {
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(9));

		mockMvc.perform(post("/api/cards")
				.contentType("application/json;charset=UTF-8")
				.content(VALID_JSON))
				.andExpect(status().isCreated());

		verify(cardService).create("レポートを書く", "todo", "2026-12-31");
	}

	// ---- Service に渡る値 ----

	@Test
	void passesNullsForMissingFields() throws Exception {
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(1));

		postJson("/api/cards", "{}").andExpect(status().isCreated());

		verify(cardService).create(isNull(), isNull(), isNull());
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesNullForExplicitNullDueDate() throws Exception {
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(1));

		postJson("/api/cards", "{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":null}")
				.andExpect(status().isCreated());

		verify(cardService).create("a", "todo", null);
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void passesTitleAsIsWithoutStripping() throws Exception {
		// 空白の除去は Service の役割。Controller は値を変えずに渡す
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(1));

		postJson("/api/cards", "{\"title\":\"\\u3000 前後 \\u3000\",\"listId\":\"todo\"}")
				.andExpect(status().isCreated());

		verify(cardService).create("\u3000 前後 \u3000", "todo", null);
	}

	@Test
	void ignoresUnknownAndServerManagedFields() throws Exception {
		when(cardService.create(any(), any(), any())).thenReturn(savedCard(9));

		String body = "{\"title\":\"レポートを書く\",\"listId\":\"todo\",\"dueDate\":\"2026-12-31\","
				+ "\"id\":999999,\"position\":12345,"
				+ "\"createdAt\":\"2000-01-01T00:00:00Z\",\"updatedAt\":\"2000-01-01T00:00:00Z\","
				+ "\"foo\":\"bar\",\"nested\":{\"a\":1},\"list\":[1,2]}";

		postJson("/api/cards", body)
				.andExpect(status().isCreated())
				// 応答は、リクエストの値ではなく、Service が返したカードのもの
				.andExpect(jsonPath("$.id").value(9))
				.andExpect(jsonPath("$.position").value(2))
				.andExpect(jsonPath("$.createdAt").value("2026-12-09T07:00:00.123456Z"));

		// Service には、3項目だけが渡る
		verify(cardService).create("レポートを書く", "todo", "2026-12-31");
		verifyNoMoreInteractions(cardService);
	}

	@Test
	void serviceBadRequestBecomesHttp400() throws Exception {
		// Service が 400 を投げた場合に、HTTP が 400 になることの確認(検証そのものは Service のテストで行う)
		when(cardService.create(any(), any(), any()))
				.thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST));

		postJson("/api/cards", VALID_JSON).andExpect(status().isBadRequest());
	}

	// ---- 文字列以外の JSON 型(400。Service は呼ばれない) ----

	/** title、listId、dueDate のそれぞれに、文字列以外の値を入れた本文(他の2項目は有効な文字列)。 */
	static List<String> bodiesWithNonStringValue() {
		List<String> nonStrings = List.of("123", "1.5", "-1", "true", "false", "[]", "[\"todo\"]", "{}", "{\"a\":1}");
		List<String> bodies = new ArrayList<>();
		for (String value : nonStrings) {
			bodies.add("{\"title\":" + value + ",\"listId\":\"todo\",\"dueDate\":\"2026-12-31\"}");
			bodies.add("{\"title\":\"a\",\"listId\":" + value + ",\"dueDate\":\"2026-12-31\"}");
			bodies.add("{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":" + value + "}");
		}
		return bodies;
	}

	@ParameterizedTest
	@MethodSource("bodiesWithNonStringValue")
	void rejectsNonStringValuesWith400(String body) throws Exception {
		postJson("/api/cards", body).andExpect(status().isBadRequest());

		verifyNoInteractions(cardService);
	}

	// ---- 本文の不正(400。Service は呼ばれない) ----

	@ParameterizedTest
	@ValueSource(strings = {
			"123", "true", "false", "\"text\"", // JSON のオブジェクトではない(数値、真偽値、文字列)
			"null", // JSON の null
			"[]", "[1,2]", "[{\"title\":\"a\",\"listId\":\"todo\"}]", // 配列
			"", "   ", // 本文が空
			"{", "{\"title\":", "not json", "{'title':'a'}", "{\"title\":\"a\",}" // 壊れた JSON
	})
	void rejectsInvalidBodyWith400(String body) throws Exception {
		postJson("/api/cards", body).andExpect(status().isBadRequest());

		verifyNoInteractions(cardService);
	}

	@Test
	void rejectsRequestWithoutBodyWith400() throws Exception {
		mockMvc.perform(post("/api/cards").contentType(MediaType.APPLICATION_JSON))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(cardService);
	}

	// ---- Content-Type(415。Service は呼ばれない)。本文は、有効な JSON ----

	@ParameterizedTest
	@ValueSource(strings = { "text/plain", "text/html", "application/xml", "application/x-www-form-urlencoded" })
	void rejectsUnsupportedContentTypeWith415(String contentType) throws Exception {
		mockMvc.perform(post("/api/cards").contentType(contentType).content(VALID_JSON))
				.andExpect(status().isUnsupportedMediaType());

		verifyNoInteractions(cardService);
	}

	@Test
	void rejectsMissingContentTypeWith415() throws Exception {
		mockMvc.perform(post("/api/cards").content(VALID_JSON))
				.andExpect(status().isUnsupportedMediaType());

		verifyNoInteractions(cardService);
	}
}
