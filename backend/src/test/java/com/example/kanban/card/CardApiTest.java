package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

	// ---- listId による絞り込み(本物の Controller、Service、Repository、PostgreSQL を通す) ----

	private static final List<String> COLUMNS = List.of("todo", "doing", "done");

	@Test
	void unfilteredIncludesCardsOfAllColumnsInOrder() throws Exception {
		Map<String, List<Long>> expected = insertCardsInAllColumns();

		String body = getBody("/api/cards");

		List<Long> inserted = expected.values().stream().flatMap(List::stream).toList();
		assertThat(idsOf(body).stream().filter(inserted::contains).toList())
				.containsExactlyElementsOf(
						COLUMNS.stream().flatMap(column -> expected.get(column).stream()).toList());
		assertOrdered(body);
	}

	@ParameterizedTest
	@ValueSource(strings = { "todo", "doing", "done" })
	void filtersByListId(String listId) throws Exception {
		Map<String, List<Long>> expected = insertCardsInAllColumns();

		String all = getBody("/api/cards");
		String body = getBody("/api/cards?listId=" + listId);

		List<Long> ids = idsOf(body);
		// 返ったすべてのカードが、指定した列のカードである(結果が空でないことも確認する)
		assertThat(listIdsOf(body)).isNotEmpty().allMatch(listId::equals);
		// 追加した、指定した列のカードが、期待する順で含まれる
		List<Long> inserted = expected.values().stream().flatMap(List::stream).toList();
		assertThat(ids.stream().filter(inserted::contains).toList())
				.containsExactlyElementsOf(expected.get(listId));
		// 追加した、他の列のカードは含まれない
		for (String other : COLUMNS) {
			if (!other.equals(listId)) {
				assertThat(ids).doesNotContainAnyElementsOf(expected.get(other));
			}
		}
		// 絞り込みが働いている(全件より少ない)
		assertThat(ids.size()).isLessThan(idsOf(all).size());
		assertOrdered(body);
	}

	@Test
	void filteredResultOrdersSamePositionById() throws Exception {
		long later = insert("テスト: 同じ順位 後", "doing", null, 2000);
		long earlier = insert("テスト: 同じ順位 先", "doing", null, 2000);
		long before = insert("テスト: 小さい順位", "doing", null, 1999);
		List<Long> inserted = List.of(later, earlier, before);

		List<Long> ids = idsOf(getBody("/api/cards?listId=doing"));

		// 同じ position は id の小さい順(later は earlier より先に追加したので、id が小さい)
		assertThat(ids.stream().filter(inserted::contains).toList())
				.containsExactly(before, later, earlier);
	}

	@Test
	void ignoresUnknownQueryParameterWithoutListId() throws Exception {
		insertCardsInAllColumns();

		assertThat(getBody("/api/cards?foo=1")).isEqualTo(getBody("/api/cards"));
	}

	@Test
	void ignoresUnknownQueryParameterWithListId() throws Exception {
		insertCardsInAllColumns();

		String filtered = getBody("/api/cards?foo=1&listId=done&bar=2");

		assertThat(filtered).isEqualTo(getBody("/api/cards?listId=done"));
		assertThat(listIdsOf(filtered)).isNotEmpty().allMatch("done"::equals);
	}

	/**
	 * 不正な listId は 400 になる。MockMvc ではエラー処理への転送が行われず本文が空になる場合があるため、
	 * ここではステータスだけを確認する(本文の形式と内部情報が含まれないことは、実際の通信で確認する)。
	 * URL はそのまま(%20 を再エンコードせずに)渡すため、URI で指定する。
	 */
	@ParameterizedTest
	@ValueSource(strings = {
			"listId=abc", // 不明な値
			"listId=", // 空文字
			"listId", // = なし
			"listId=TODO", "listId=Todo", "listId=DOING", // 大文字・小文字
			"listId=%20todo", "listId=todo%20", "listId=%20todo%20", // 前後の空白
			"listId=todo&listId=doing", // 異なる値の複数指定
			"listId=todo&listId=todo", // 同じ値の複数指定
			"listId=todo,doing" // カンマ区切り(1つの値として扱われる)
	})
	void rejectsInvalidListIdWithBadRequest(String query) throws Exception {
		mockMvc.perform(get(URI.create("/api/cards?" + query)))
				.andExpect(status().isBadRequest());
	}

	/** 3列に3行ずつ追加する。戻り値は、列ごとの、期待する並び順(position、id の順)の id の一覧。 */
	private Map<String, List<Long>> insertCardsInAllColumns() {
		Map<String, List<Long>> expected = new LinkedHashMap<>();
		for (String listId : COLUMNS) {
			long first = insert("テスト: " + listId + " 1", listId, null, 1001);
			long second = insert("テスト: " + listId + " 2", listId, null, 1000);
			long third = insert("テスト: " + listId + " 3", listId, null, 1001); // first と同じ position
			expected.put(listId, List.of(second, first, third));
		}
		return expected;
	}

	private static List<Long> idsOf(String body) {
		List<Number> ids = JsonPath.read(body, "$[*].id");
		return ids.stream().map(Number::longValue).toList();
	}

	private static List<String> listIdsOf(String body) {
		return JsonPath.read(body, "$[*].listId");
	}

	/** 応答全体が、列の順(todo → doing → done)、position、id の順に並んでいることを確認する。 */
	private static void assertOrdered(String body) {
		List<Long> ids = idsOf(body);
		List<String> listIds = listIdsOf(body);
		List<Number> positions = JsonPath.read(body, "$[*].position");
		for (int i = 1; i < ids.size(); i++) {
			int previousColumn = COLUMNS.indexOf(listIds.get(i - 1));
			int column = COLUMNS.indexOf(listIds.get(i));
			long previousPosition = positions.get(i - 1).longValue();
			long position = positions.get(i).longValue();
			boolean ordered = previousColumn < column
					|| (previousColumn == column && previousPosition < position)
					|| (previousColumn == column && previousPosition == position && ids.get(i - 1) < ids.get(i));
			assertThat(ordered).as("%d 番目と %d 番目の並び順", i - 1, i).isTrue();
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
