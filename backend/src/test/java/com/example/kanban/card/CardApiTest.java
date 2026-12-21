package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
				.containsOnlyKeys("id", "title", "listId", "dueDate", "position", "description", "priority",
						"createdAt", "updatedAt")
				.containsEntry("title", "テスト: 期限なし")
				.containsEntry("description", "")
				.containsEntry("priority", "medium")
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

	// ---- 登録 POST /api/cards(本物の Controller、Service、Repository、PostgreSQL を通す) ----
	// 登録した行は、クラスの @Transactional により、各テストの終了時にロールバックされる。
	// 既存のカードの件数や position には依存しない(必要な値は、テストの中で先に取得する)。
	// MockMvc ではエラーの本文が空になる場合があるため、エラーはステータスだけを確認する
	// (本文の4項目は、実際の通信で確認する)。

	/** DB の1行(カードの7項目)。照合に使う。 */
	private record Row(long id, String title, String listId, LocalDate dueDate, int position,
			OffsetDateTime createdAt, OffsetDateTime updatedAt) {
	}

	private static final String LOCATION_PREFIX = "http://localhost/api/cards/";

	@Test
	void createReturns201AndMatchesDatabase() throws Exception {
		int expectedPosition = maxPosition("doing") + 1;

		var result = postJson("{\"title\":\"  テスト: 登録  \",\"listId\":\"doing\",\"dueDate\":\"2026-12-31\"}")
				.andExpect(status().isCreated())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andReturn();
		String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

		// 応答: 7項目だけ。値は、title の前後の空白が除かれ、position はその列の最大値 + 1
		Map<String, Object> card = JsonPath.read(body, "$");
		assertThat(card).containsOnlyKeys("id", "title", "listId", "dueDate", "position", "description", "priority",
				"createdAt", "updatedAt")
				.containsEntry("title", "テスト: 登録")
				.containsEntry("listId", "doing")
				.containsEntry("dueDate", "2026-12-31")
				.containsEntry("position", expectedPosition);
		long id = ((Number) card.get("id")).longValue();
		assertThat(result.getResponse().getHeader("Location")).isEqualTo(LOCATION_PREFIX + id);

		// 日時: UTC(末尾が Z)の ISO 8601。登録時は、作成日時と更新日時が同じ
		String createdAt = (String) card.get("createdAt");
		assertThat(createdAt).endsWith("Z");
		assertThat((String) card.get("updatedAt")).isEqualTo(createdAt);

		// DB の内容と照合する
		Row row = selectRow(id);
		assertThat(row.title()).isEqualTo("テスト: 登録");
		assertThat(row.listId()).isEqualTo("doing");
		assertThat(row.dueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
		assertThat(row.position()).isEqualTo(expectedPosition);
		assertThat(row.createdAt().toInstant()).isEqualTo(Instant.parse(createdAt));
		assertThat(row.updatedAt()).isEqualTo(row.createdAt());
	}

	@Test
	void locationHeaderPointsToTheCreatedCard() throws Exception {
		// 1. POST が 201 になり、Location ヘッダーが存在する
		var result = postJson("{\"title\":\"テスト: Location\",\"listId\":\"todo\",\"dueDate\":\"2026-12-31\"}")
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andReturn();
		String postBody = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		long id = createdId(postBody);

		// 2. 実際の応答ヘッダーから Location を取り出す。登録したカードの id に対応する絶対 URL である
		String location = result.getResponse().getHeader("Location");
		assertThat(URI.create(location).isAbsolute()).isTrue();
		assertThat(location).isEqualTo(LOCATION_PREFIX + id);

		// 3. 取得した Location の URL に、そのまま GET を送る
		String fetched = mockMvc.perform(get(URI.create(location)))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		// 4. GET で返ったカードが、POST で返ったカードと一致する(JSON の文字列ではなく、項目ごとに比較する)
		Map<String, Object> posted = JsonPath.read(postBody, "$");
		Map<String, Object> got = JsonPath.read(fetched, "$");
		assertThat(got).isEqualTo(posted);
	}

	@Test
	void createdCardAppearsAtTheEndOfItsColumnInGet() throws Exception {
		long first = createdId(postCreated("{\"title\":\"テスト: 末尾 1\",\"listId\":\"todo\"}"));
		long second = createdId(postCreated("{\"title\":\"テスト: 末尾 2\",\"listId\":\"todo\"}"));

		String column = getBody("/api/cards?listId=todo");
		String all = getBody("/api/cards");

		List<Long> columnIds = idsOf(column);
		assertThat(columnIds.subList(columnIds.size() - 2, columnIds.size())).containsExactly(first, second);
		assertThat(idsOf(all)).contains(first, second);
		assertOrdered(all); // 既存の GET の並び順(列の順、position、id)が保たれている
	}

	// ---- 登録: position ----

	@Test
	void positionIsMaxPlusOneOfTheTargetColumn() throws Exception {
		// 既存の最大値に依存しないよう、現在の最大値より十分大きい値のカードを先に追加する
		int base = maxPosition("todo") + 1000;
		insert("テスト: 最大の position", "todo", null, base);
		List<Row> before = snapshot();

		long first = createdId(postCreated("{\"title\":\"テスト: pos 1\",\"listId\":\"todo\"}"));
		long second = createdId(postCreated("{\"title\":\"テスト: pos 2\",\"listId\":\"todo\"}"));

		assertThat(selectRow(first).position()).isEqualTo(base + 1);
		assertThat(selectRow(second).position()).isEqualTo(base + 2);
		assertExistingRowsUnchanged(before);
	}

	@Test
	void eachColumnHasItsOwnPosition() throws Exception {
		int todoMax = maxPosition("todo");
		int doingMax = maxPosition("doing");
		int doneMax = maxPosition("done");
		List<Row> before = snapshot();

		long done = createdId(postCreated("{\"title\":\"テスト: done\",\"listId\":\"done\"}"));
		long todo = createdId(postCreated("{\"title\":\"テスト: todo\",\"listId\":\"todo\"}"));

		assertThat(selectRow(done).position()).isEqualTo(doneMax + 1);
		assertThat(selectRow(todo).position()).isEqualTo(todoMax + 1);
		assertThat(maxPosition("doing")).isEqualTo(doingMax); // 登録していない列は変わらない
		assertExistingRowsUnchanged(before);
	}

	// ---- 登録: title、dueDate ----

	static List<Arguments> jsonTitlesAndSavedTitles() {
		// 1つ目は、JSON の中に書く title(\\u3000 は全角スペース、\\t はタブ、\\n は改行の JSON の書き方)
		return List.of(
				Arguments.of("  テスト: 空白  ", "テスト: 空白"),
				Arguments.of("\\u3000テスト: 全角\\u3000", "テスト: 全角"),
				Arguments.of("\\tテスト: タブ\\n", "テスト: タブ"),
				Arguments.of("テスト: 内部 の\\u3000空白", "テスト: 内部 の\u3000空白")); // 内部の空白は残る
	}

	@ParameterizedTest
	@MethodSource("jsonTitlesAndSavedTitles")
	void createStoresTitleWithoutLeadingAndTrailingWhitespace(String jsonTitle, String expected) throws Exception {
		long id = createdId(postCreated("{\"title\":\"" + jsonTitle + "\",\"listId\":\"todo\"}"));

		assertThat(selectRow(id).title()).isEqualTo(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"title\":\"テスト: 期限の省略\",\"listId\":\"todo\"}",
			"{\"title\":\"テスト: 期限 null\",\"listId\":\"todo\",\"dueDate\":null}" })
	void createWithoutDueDateStoresNullAndKeepsTheField(String json) throws Exception {
		String body = postCreated(json);

		Map<String, Object> card = JsonPath.read(body, "$");
		assertThat(card).containsEntry("dueDate", null); // 項目は省略されず、null で返る
		assertThat(selectRow(createdId(body)).dueDate()).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "2000-01-01", "2024-02-29", "0001-01-01", "9999-12-31" })
	void createAcceptsPastAndBoundaryDueDates(String dueDate) throws Exception {
		String body = postCreated(
				"{\"title\":\"テスト: 期限 " + dueDate + "\",\"listId\":\"done\",\"dueDate\":\"" + dueDate + "\"}");

		assertThat(JsonPath.<String>read(body, "$.dueDate")).isEqualTo(dueDate);
		assertThat(selectRow(createdId(body)).dueDate()).isEqualTo(LocalDate.parse(dueDate));
	}

	@Test
	void createAllowsTheSameTitleTwice() throws Exception {
		long before = countCards();

		long first = createdId(postCreated("{\"title\":\"テスト: 同名\",\"listId\":\"todo\"}"));
		long second = createdId(postCreated("{\"title\":\"テスト: 同名\",\"listId\":\"todo\"}"));

		assertThat(second).isNotEqualTo(first);
		assertThat(selectRow(first).title()).isEqualTo(selectRow(second).title());
		assertThat(countCards()).isEqualTo(before + 2);
	}

	@Test
	void createIgnoresIdPositionTimestampsAndUnknownFields() throws Exception {
		int expectedPosition = maxPosition("todo") + 1;
		long beforeCount = countCards();

		String body = postCreated("{\"title\":\"テスト: 無視\",\"listId\":\"todo\","
				+ "\"id\":987654321,\"position\":987654321,"
				+ "\"createdAt\":\"2000-01-01T00:00:00Z\",\"updatedAt\":\"2000-01-01T00:00:00Z\","
				+ "\"foo\":\"bar\",\"nested\":{\"a\":1}}");

		long id = createdId(body);
		Row row = selectRow(id);
		assertThat(id).isNotEqualTo(987654321L);
		assertThat(row.position()).isEqualTo(expectedPosition); // サーバーが決めた値
		assertThat(row.createdAt().toInstant()).isAfter(Instant.parse("2020-01-01T00:00:00Z"));
		assertThat(row.updatedAt()).isEqualTo(row.createdAt());
		assertThat(countCards()).isEqualTo(beforeCount + 1);
	}

	// ---- 登録: 不正な入力(400。何も保存されない) ----

	static List<String> invalidCreateBodies() {
		return List.of(
				// title
				"{\"listId\":\"todo\"}", // 欠落
				"{\"title\":null,\"listId\":\"todo\"}",
				"{\"title\":\"\",\"listId\":\"todo\"}",
				"{\"title\":\"   \",\"listId\":\"todo\"}",
				"{\"title\":\"\\u3000\",\"listId\":\"todo\"}", // 全角スペースだけ
				"{\"title\":\"\\t\\n\",\"listId\":\"todo\"}", // タブと改行だけ
				"{\"title\":\"\\u0000\",\"listId\":\"todo\"}", // NUL 文字
				"{\"title\":\"a\\u0000b\",\"listId\":\"todo\"}",
				"{\"title\":123,\"listId\":\"todo\"}", // 文字列以外
				"{\"title\":true,\"listId\":\"todo\"}",
				"{\"title\":[],\"listId\":\"todo\"}",
				"{\"title\":{},\"listId\":\"todo\"}",
				// listId
				"{\"title\":\"a\"}", // 欠落
				"{\"title\":\"a\",\"listId\":null}",
				"{\"title\":\"a\",\"listId\":\"\"}",
				"{\"title\":\"a\",\"listId\":\"abc\"}",
				"{\"title\":\"a\",\"listId\":\"TODO\"}",
				"{\"title\":\"a\",\"listId\":\" todo\"}",
				"{\"title\":\"a\",\"listId\":1}",
				// dueDate
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"\"}",
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"2026-02-30\"}",
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"0000-01-01\"}",
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"2026-12-1\"}",
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"2026-12-31T00:00:00\"}",
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":\"２０２６-１２-３１\"}", // 全角数字
				"{\"title\":\"a\",\"listId\":\"todo\",\"dueDate\":20261231}",
				// 本文
				"{", "", "[]", "null", "123");
	}

	@ParameterizedTest
	@MethodSource("invalidCreateBodies")
	void createRejectsInvalidInputAndSavesNothing(String json) throws Exception {
		List<Row> before = snapshot();

		postJson(json).andExpect(status().isBadRequest());

		assertThat(snapshot()).isEqualTo(before); // 件数も、すべての行の内容も変わらない
	}

	@Test
	void createRejectsUnsupportedContentTypeAndSavesNothing() throws Exception {
		List<Row> before = snapshot();

		mockMvc.perform(post("/api/cards").contentType(MediaType.TEXT_PLAIN)
				.content("{\"title\":\"a\",\"listId\":\"todo\"}"))
				.andExpect(status().isUnsupportedMediaType());

		assertThat(snapshot()).isEqualTo(before);
	}

	// ---- 登録のためのヘルパー ----

	private org.springframework.test.web.servlet.ResultActions postJson(String json) throws Exception {
		return mockMvc.perform(post("/api/cards").contentType(MediaType.APPLICATION_JSON).content(json));
	}

	/** 201 になることを確認して、応答の本文を返す。 */
	private String postCreated(String json) throws Exception {
		return postJson(json)
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
	}

	private static long createdId(String body) {
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	/** 列の position の最大値。カードがなければ -1。 */
	private int maxPosition(String listId) {
		return jdbcClient.sql("select coalesce(max(position), -1) from cards where list_id = :listId")
				.param("listId", listId)
				.query(Integer.class)
				.single();
	}

	private long countCards() {
		return jdbcClient.sql("select count(*) from cards").query(Long.class).single();
	}

	private Row selectRow(long id) {
		return jdbcClient.sql("""
				select id, title, list_id, due_date, position, created_at, updated_at
				from cards where id = :id
				""")
				.param("id", id)
				.query(CardApiTest::toRow)
				.single();
	}

	/** すべての行を、id の順で取得する。登録の前後の比較に使う。 */
	private List<Row> snapshot() {
		return jdbcClient.sql("""
				select id, title, list_id, due_date, position, created_at, updated_at
				from cards order by id
				""")
				.query(CardApiTest::toRow)
				.list();
	}

	/** 登録前から存在した行が、すべての項目で変わっていないことを確認する(新しい行は対象外)。 */
	private void assertExistingRowsUnchanged(List<Row> before) {
		List<Long> beforeIds = before.stream().map(Row::id).toList();
		assertThat(snapshot().stream().filter(row -> beforeIds.contains(row.id())).toList())
				.isEqualTo(before);
	}

	private static Row toRow(java.sql.ResultSet rs, int rowNumber) throws java.sql.SQLException {
		return new Row(
				rs.getLong("id"),
				rs.getString("title"),
				rs.getString("list_id"),
				rs.getObject("due_date", LocalDate.class),
				rs.getInt("position"),
				rs.getObject("created_at", OffsetDateTime.class),
				rs.getObject("updated_at", OffsetDateTime.class));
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
