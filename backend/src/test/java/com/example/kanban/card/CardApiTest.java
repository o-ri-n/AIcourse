package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 実際の PostgreSQL を使う API のテスト。事前に DB を起動しておくこと。
 * 追加したデータは各テストの終了時にロールバックされる。既存データの件数や id には依存しない。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CardApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void listsCardsByColumnThenPositionThenId() throws Exception {
		long done = insert("テスト: 完了", "done", null, 0);
		long doing = insert("テスト: 進行中", "doing", null, 0);
		long todoSecond = insert("テスト: ToDo 2番目", "todo", null, 1001);
		long todoFirst = insert("テスト: ToDo 1番目", "todo", null, 1000);
		long todoSamePosition = insert("テスト: ToDo 同じ順位", "todo", null, 1001);
		List<Long> inserted = List.of(done, doing, todoSecond, todoFirst, todoSamePosition);

		String body = getBody("/api/cards");

		List<Number> ids = JsonPath.read(body, "$[*].id");
		assertThat(ids.stream().map(Number::longValue).filter(inserted::contains))
				.containsExactly(todoFirst, todoSecond, todoSamePosition, doing, done);
	}

	@Test
	void listIncludesAllFieldsAndNullDueDate() throws Exception {
		long id = insert("テスト: 期限なし", "todo", null, 0);

		String body = getBody("/api/cards");

		List<Map<String, Object>> found = JsonPath.read(body, "$[?(@.id == " + id + ")]");
		assertThat(found).hasSize(1);
		assertThat(found.get(0))
				.containsOnlyKeys("id", "title", "listId", "dueDate", "position", "createdAt", "updatedAt")
				.containsEntry("title", "テスト: 期限なし")
				.containsEntry("dueDate", null);
	}

	@Test
	void returnsCardByIdWithUtcTimestamps() throws Exception {
		long id = insert("テスト: 1件取得", "doing", LocalDate.of(2026, 1, 31), 3);

		mockMvc.perform(get("/api/cards/{id}", id))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.title").value("テスト: 1件取得"))
				.andExpect(jsonPath("$.listId").value("doing"))
				.andExpect(jsonPath("$.dueDate").value("2026-01-31"))
				.andExpect(jsonPath("$.position").value(3))
				.andExpect(jsonPath("$.createdAt").value("2026-01-02T03:34:56.123456Z"))
				.andExpect(jsonPath("$.updatedAt").value("2026-02-03T15:00:00Z"));
	}

	@Test
	void keepsNullDueDateFieldForSingleCard() throws Exception {
		long id = insert("テスト: 期限なし", "done", null, 0);

		String body = getBody("/api/cards/" + id);

		Map<String, Object> card = JsonPath.read(body, "$");
		assertThat(card).containsEntry("dueDate", null);
	}

	@Test
	void returns404ForMissingId() throws Exception {
		long maxId = jdbcClient.sql("select coalesce(max(id), 0) from cards")
				.query(Long.class)
				.single();

		for (long id : new long[] { maxId + 1, 0, -1 }) {
			mockMvc.perform(get("/api/cards/{id}", id))
					.andExpect(status().isNotFound());
		}
	}

	@Test
	void returns400ForInvalidId() throws Exception {
		for (String id : List.of("abc", "1.5", "9223372036854775808")) {
			mockMvc.perform(get("/api/cards/{id}", id))
					.andExpect(status().isBadRequest());
		}
	}

	/** 200 と JSON が返ることを確認して、本文を取り出す。 */
	private String getBody(String url) throws Exception {
		return mockMvc.perform(get(url))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andReturn()
				.getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
	}

	/** テスト用の行を追加し、自動採番された id を返す。日時は UTC 変換を確認するため +09:00 で指定する。 */
	private long insert(String title, String listId, LocalDate dueDate, int position) {
		return jdbcClient.sql("""
				insert into cards (title, list_id, due_date, position, created_at, updated_at)
				values (:title, :listId, :dueDate, :position, :createdAt, :updatedAt)
				returning id
				""")
				.param("title", title)
				.param("listId", listId)
				.param("dueDate", dueDate, Types.DATE)
				.param("position", position)
				.param("createdAt", OffsetDateTime.parse("2026-01-02T12:34:56.123456+09:00"))
				.param("updatedAt", OffsetDateTime.parse("2026-02-04T00:00:00+09:00"))
				.query(Long.class)
				.single();
	}
}
