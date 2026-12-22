package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * PUT /api/cards/{id} と PUT /api/cards/{id}/position を、実際の PostgreSQL で確認するテスト(Issue #15)。
 * 本物の Controller、Service、Repository を通す。列の中のカードを自分で決めるため、空の DB(kanban_test)で行う。
 *
 * <p>通常の実行ではスキップする。必要な環境変数は、CardCreateEmptyDatabaseTest と同じ次の2つ。
 * <ul>
 * <li>RUN_EMPTY_DB_TEST=true : このテストの実行を許可する(第1層)</li>
 * <li>DB_NAME=kanban_test : 接続先をテスト専用 DB にする</li>
 * </ul>
 *
 * <p>安全対策は、CardCreateEmptyDatabaseTest と同じ3層である。
 * <ol>
 * <li>第1層: RUN_EMPTY_DB_TEST が true でなければスキップする。</li>
 * <li>第2層: DB_NAME が kanban_test で、かつ実際の接続先(current_database())も kanban_test であることを
 * 確認する。違えば、スキップではなく失敗させる。</li>
 * <li>第3層: cards の件数が 0 であることを確認する。0 でなければ失敗させる。</li>
 * </ol>
 * 3層の確認は、各テストの前(@BeforeEach)に行う。確認に失敗した場合は、テストの本体は実行されない。
 *
 * <p>このクラスは DB に書き込むが、クラスの @Transactional により、各テストの終了時にロールバックされる。
 * kanban_test は空のまま残る。DELETE、TRUNCATE、DROP は使わない。ロールバックしても、IDENTITY の番号は進む。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_EMPTY_DB_TEST", matches = "true")
class CardUpdateEmptyDatabaseTest {

	private static final String TEST_DATABASE = "kanban_test";

	/** テストで登録するカードの created_at と updated_at。更新で、updated_at がこれより後になることを確認する。 */
	private static final OffsetDateTime OLD = OffsetDateTime.parse("2026-01-02T03:04:05Z");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	/** 接続先がテスト専用 DB であり、cards が空であることを、テストの前に毎回確認する。 */
	@BeforeEach
	void verifyConnectedToEmptyTestDatabase() {
		assertThat(System.getenv("DB_NAME"))
				.as("環境変数 DB_NAME は %s でなければならない", TEST_DATABASE)
				.isEqualTo(TEST_DATABASE);
		assertThat(jdbcClient.sql("select current_database()").query(String.class).single())
				.as("実際の接続先のデータベースは %s でなければならない", TEST_DATABASE)
				.isEqualTo(TEST_DATABASE);
		assertThat(count())
				.as("%s の cards は空でなければならない(データは削除しない)", TEST_DATABASE)
				.isZero();
	}

	// ---- PUT /api/cards/{id}: 内容の更新 ----

	@Test
	void updatesAllFieldsKeepsPositionAndRefreshesUpdatedAt() throws Exception {
		long other = insert("他", "todo", 0);
		long id = insert("元の題", "todo", 1);

		putJson("/api/cards/" + id, json("  新しい題 ", " 詳細\n二行目 ", "2026-12-31", "high", "todo"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("新しい題"))
				.andExpect(jsonPath("$.description").value(" 詳細\n二行目 "))
				.andExpect(jsonPath("$.dueDate").value("2026-12-31"))
				.andExpect(jsonPath("$.priority").value("high"))
				.andExpect(jsonPath("$.listId").value("todo"))
				.andExpect(jsonPath("$.position").value(1));

		assertThat(row(id)).containsEntry("title", "新しい題").containsEntry("priority", "high")
				.containsEntry("description", " 詳細\n二行目 ").containsEntry("position", 1);
		assertThat(updatedAt(id)).isAfter(OLD);
		assertThat(createdAt(id)).isEqualTo(OLD);
		assertThat(updatedAt(other)).isEqualTo(OLD);
	}

	@Test
	void nullDueDateClearsDueDateAndEmptyDescriptionIsAllowed() throws Exception {
		long id = insert("題", "doing", 0);
		jdbcClient.sql("update cards set due_date = '2026-01-01', description = 'あり' where id = :id")
				.param("id", id).update();

		putJson("/api/cards/" + id, "{\"title\":\"題\",\"description\":\"\",\"dueDate\":null,"
				+ "\"priority\":\"low\",\"listId\":\"doing\"}")
				.andExpect(status().isOk())
				// 期限なし: dueDate という項目が存在し、かつ、その値が null である(欠落とは区別する)
				.andExpect(jsonPath("$.dueDate").hasJsonPath())
				.andExpect(jsonPath("$.dueDate").value(nullValue()))
				.andExpect(jsonPath("$.description").value(""));

		assertThat(row(id)).containsEntry("due_date", null).containsEntry("description", "")
				.containsEntry("priority", "low");
	}

	// ---- PUT /api/cards/{id}: ステータスの変更 ----

	@Test
	void changingListMovesToEndOfTargetAndRenumbersSourceWithoutTouchingOthers() throws Exception {
		// 移動元(todo)の position は、欠番と重複がある(5, 5, 9)。移動先(done)は 0, 1
		long first = insert("t1", "todo", 5);
		long moving = insert("t2", "todo", 5);
		long last = insert("t3", "todo", 9);
		long d0 = insert("d0", "done", 0);
		long d1 = insert("d1", "done", 1);

		putJson("/api/cards/" + moving, json("t2", "", null, "medium", "done"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.listId").value("done"))
				.andExpect(jsonPath("$.position").value(2)); // 移動先の最大値 + 1

		assertThat(positionsOf("todo")).containsExactly(first + ":0", last + ":1"); // 振り直し
		assertThat(positionsOf("done")).containsExactly(d0 + ":0", d1 + ":1", moving + ":2");
		assertThat(updatedAt(moving)).isAfter(OLD);
		assertThat(updatedAt(first)).isEqualTo(OLD); // 振り直しだけのカードの updated_at は変わらない
		assertThat(updatedAt(last)).isEqualTo(OLD);
		assertThat(updatedAt(d0)).isEqualTo(OLD);
	}

	@Test
	void changingListToEmptyListPutsPositionZero() throws Exception {
		long id = insert("題", "todo", 3);

		putJson("/api/cards/" + id, json("題", "", null, "medium", "doing"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.position").value(0));
		assertThat(positionsOf("todo")).isEmpty();
	}

	// ---- PUT /api/cards/{id}: 400 と 404(何も保存しない) ----

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"title\":\"  \",\"description\":\"\",\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"priority\":\"urgent\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"priority\":\"low\",\"listId\":\"TODO\"}",
			"{\"title\":\"a\",\"description\":\"\",\"dueDate\":\"2026-02-30\",\"priority\":\"low\",\"listId\":\"todo\"}",
			"{\"title\":\"a\",\"description\":\"\",\"priority\":\"low\"}",
			"{\"title\":\"a\",\"description\":\"\\u0000\",\"priority\":\"low\",\"listId\":\"todo\"}",
			"{broken" })
	void invalidInputReturns400AndChangesNothing(String body) throws Exception {
		long id = insert("元の題", "todo", 0);
		Map<String, Object> before = row(id);

		putJson("/api/cards/" + id, body).andExpect(status().isBadRequest());

		assertThat(row(id)).isEqualTo(before);
	}

	@Test
	void unknownIdReturns404AndInvalidInputForUnknownIdReturns400() throws Exception {
		insert("題", "todo", 0);

		putJson("/api/cards/999999999", json("題", "", null, "medium", "todo")).andExpect(status().isNotFound());
		putJson("/api/cards/999999999", json("", "", null, "medium", "todo")).andExpect(status().isBadRequest());
		assertThat(count()).isEqualTo(1);
	}

	// ---- PUT /api/cards/{id}/position ----

	@Test
	void movesByDisplayIndexEvenWithGapsAndDuplicatesInPosition() throws Exception {
		// 表示順(position、id): a, b, c, d(b と c は同じ position、d は欠番の先)
		long a = insert("a", "doing", 3);
		long b = insert("b", "doing", 10);
		long c = insert("c", "doing", 10);
		long d = insert("d", "doing", 40);
		long otherList = insert("x", "todo", 7);

		move(c, 3).andExpect(status().isOk()).andExpect(jsonPath("$.position").value(3));
		assertThat(order("doing")).containsExactly(a, b, d, c);
		assertThat(positions("doing")).containsExactly(0, 1, 2, 3);

		move(c, 0).andExpect(status().isOk());
		assertThat(order("doing")).containsExactly(c, a, b, d);

		move(c, 1).andExpect(status().isOk());
		assertThat(order("doing")).containsExactly(a, c, b, d);

		// 動かしたカードだけ updated_at が変わる。他の列は変わらない
		assertThat(updatedAt(c)).isAfter(OLD);
		assertThat(updatedAt(a)).isEqualTo(OLD);
		assertThat(updatedAt(d)).isEqualTo(OLD);
		assertThat(updatedAt(otherList)).isEqualTo(OLD);
		assertThat(row(otherList)).containsEntry("position", 7);
	}

	@Test
	void movingToCurrentIndexReturns200AndNormalizesPositions() throws Exception {
		long a = insert("a", "todo", 4);
		long b = insert("b", "todo", 9);

		move(a, 0).andExpect(status().isOk());

		assertThat(order("todo")).containsExactly(a, b);
		assertThat(positions("todo")).containsExactly(0, 1);
	}

	@Test
	void moveChecksTypeThenExistenceThenUpperBound() throws Exception {
		long a = insert("a", "todo", 0);
		insert("b", "todo", 1);

		// 1. 型・必須・負数(400): 存在しない id でも 400
		putJson("/api/cards/999999999/position", "{\"position\":-1}").andExpect(status().isBadRequest());
		putJson("/api/cards/999999999/position", "{}").andExpect(status().isBadRequest());
		putJson("/api/cards/" + a + "/position", "{\"position\":\"1\"}").andExpect(status().isBadRequest());
		putJson("/api/cards/" + a + "/position", "{\"position\":1.5}").andExpect(status().isBadRequest());
		// 2. カードの存在(404): 上限を超える値でも 404
		putJson("/api/cards/999999999/position", "{\"position\":1000}").andExpect(status().isNotFound());
		// 3. 上限(400): 2 件の列では、最大は 1
		putJson("/api/cards/" + a + "/position", "{\"position\":2}").andExpect(status().isBadRequest());
		putJson("/api/cards/" + a + "/position", "{\"position\":99999999999999999999999}")
				.andExpect(status().isBadRequest());

		assertThat(positions("todo")).containsExactly(0, 1); // 何も変わっていない
	}

	// ---- PUT /api/cards/{id}/position: 別の列へ移動(Issue #17) ----

	@Test
	void movesToAnotherListAtMiddleFrontAndEndAndRenumbersBothLists() throws Exception {
		long a = insert("a", "todo", 0);
		long b = insert("b", "todo", 1);
		long c = insert("c", "todo", 2);
		long d = insert("d", "doing", 0);
		long e = insert("e", "doing", 1);
		long x = insert("x", "done", 0);

		// 途中(index 1)
		moveTo(b, 1, "doing").andExpect(status().isOk())
				.andExpect(jsonPath("$.listId").value("doing"))
				.andExpect(jsonPath("$.position").value(1));
		assertThat(order("doing")).containsExactly(d, b, e);
		assertThat(positions("doing")).containsExactly(0, 1, 2);
		assertThat(order("todo")).containsExactly(a, c);
		assertThat(positions("todo")).containsExactly(0, 1);

		// 先頭(index 0)
		moveTo(a, 0, "doing").andExpect(status().isOk()).andExpect(jsonPath("$.position").value(0));
		assertThat(order("doing")).containsExactly(a, d, b, e);
		assertThat(positions("doing")).containsExactly(0, 1, 2, 3);
		assertThat(order("todo")).containsExactly(c);

		// 末尾(index = 移動先のカード数)。移動元(todo)は空になる
		moveTo(c, 1, "done").andExpect(status().isOk()).andExpect(jsonPath("$.position").value(1));
		assertThat(order("done")).containsExactly(x, c);
		assertThat(positions("done")).containsExactly(0, 1);
		assertThat(order("todo")).isEmpty();

		// updated_at は、動かしたカードだけが更新される。内容は変わらない
		assertThat(updatedAt(a)).isAfter(OLD);
		assertThat(updatedAt(b)).isAfter(OLD);
		assertThat(updatedAt(c)).isAfter(OLD);
		assertThat(updatedAt(d)).isEqualTo(OLD);
		assertThat(updatedAt(e)).isEqualTo(OLD);
		assertThat(updatedAt(x)).isEqualTo(OLD);
		assertThat(row(b)).containsEntry("title", "b").containsEntry("list_id", "doing")
				.containsEntry("description", "").containsEntry("priority", "medium");
		assertThat(createdAt(b)).isEqualTo(OLD);
	}

	@Test
	void movesToAnEmptyList() throws Exception {
		long a = insert("a", "todo", 0);
		long b = insert("b", "todo", 1);

		moveTo(a, 0, "done").andExpect(status().isOk())
				.andExpect(jsonPath("$.listId").value("done"))
				.andExpect(jsonPath("$.position").value(0));

		assertThat(order("done")).containsExactly(a);
		assertThat(order("todo")).containsExactly(b);
		assertThat(positions("todo")).containsExactly(0);
	}

	@Test
	void movesToAnotherListWithGapsAndDuplicatesInPositionOfBothLists() throws Exception {
		// 移動元の表示順: t1, t2(同じ position 5。id 順)、t3(9)。移動先: g1, g2(同じ position 3)、g3(40)
		long t1 = insert("t1", "todo", 5);
		long t2 = insert("t2", "todo", 5);
		long t3 = insert("t3", "todo", 9);
		long g1 = insert("g1", "doing", 3);
		long g2 = insert("g2", "doing", 3);
		long g3 = insert("g3", "doing", 40);

		moveTo(t2, 2, "doing").andExpect(status().isOk());

		assertThat(order("doing")).containsExactly(g1, g2, t2, g3);
		assertThat(positions("doing")).containsExactly(0, 1, 2, 3);
		assertThat(order("todo")).containsExactly(t1, t3);
		assertThat(positions("todo")).containsExactly(0, 1);
		assertThat(updatedAt(t1)).isEqualTo(OLD);
		assertThat(updatedAt(g3)).isEqualTo(OLD);
	}

	@ParameterizedTest
	@ValueSource(strings = { "null", "\"\"", "\"TODO\"", "\" doing\"", "\"unknown\"", "1", "true", "[\"doing\"]",
			"{}" })
	void invalidListIdReturns400AndChangesNothing(String listIdJson) throws Exception {
		long a = insert("a", "todo", 0);
		insert("b", "doing", 0);
		List<String> before = snapshot();

		putJson("/api/cards/" + a + "/position", "{\"position\":0,\"listId\":" + listIdJson + "}")
				.andExpect(status().isBadRequest());
		// 存在しない id でも、404 ではなく 400
		putJson("/api/cards/999999999/position", "{\"position\":0,\"listId\":" + listIdJson + "}")
				.andExpect(status().isBadRequest());

		assertThat(snapshot()).isEqualTo(before); // list_id、position、updated_at が、すべて変わっていない
	}

	@Test
	void moveToAnotherListChecksUpperBoundOfTheTargetListAndExistence() throws Exception {
		long a = insert("a", "todo", 0);
		long b = insert("b", "todo", 1);
		long d = insert("d", "doing", 0);
		long e = insert("e", "doing", 1);
		List<String> before = snapshot();

		// 移動先が 2 件: 3 以上は 400。大きすぎる値も 400
		moveTo(a, 3, "doing").andExpect(status().isBadRequest());
		putJson("/api/cards/" + a + "/position", "{\"position\":99999999999999999999999,\"listId\":\"doing\"}")
				.andExpect(status().isBadRequest());
		// 空の列(done): 1 以上は 400
		moveTo(a, 1, "done").andExpect(status().isBadRequest());
		// 存在しない id は 404(範囲内の値でも)
		moveTo(999999999, 0, "doing").andExpect(status().isNotFound());
		assertThat(snapshot()).isEqualTo(before); // 何も変わっていない

		// 末尾(index 2)は許される
		moveTo(b, 2, "doing").andExpect(status().isOk());
		assertThat(order("doing")).containsExactly(d, e, b);
		assertThat(order("todo")).containsExactly(a);
	}

	@Test
	void sameListIdBehavesLikeOmittedAndKeepsTheSameListUpperBound() throws Exception {
		long a = insert("a", "todo", 4);
		long b = insert("b", "todo", 9);

		moveTo(a, 1, "todo").andExpect(status().isOk()).andExpect(jsonPath("$.listId").value("todo"));
		assertThat(order("todo")).containsExactly(b, a);
		assertThat(positions("todo")).containsExactly(0, 1);
		assertThat(updatedAt(a)).isAfter(OLD);
		assertThat(updatedAt(b)).isEqualTo(OLD);

		List<String> before = snapshot();
		moveTo(a, 2, "todo").andExpect(status().isBadRequest()); // 同じ列では、2 件の最大は 1
		assertThat(snapshot()).isEqualTo(before);
	}

	@Test
	void movingToCurrentIndexUpdatesOnlyTheMovedCardsUpdatedAt() throws Exception {
		// 既存の動作の確認(listId を省略した、元の位置の指定): 200。並びは変わらず、動かしたカードだけ updated_at が更新される
		long a = insert("a", "todo", 0);
		long b = insert("b", "todo", 1);

		move(b, 1).andExpect(status().isOk());

		assertThat(order("todo")).containsExactly(a, b);
		assertThat(positions("todo")).containsExactly(0, 1);
		assertThat(updatedAt(b)).isAfter(OLD);
		assertThat(updatedAt(a)).isEqualTo(OLD);
	}

	// ---- POST と GET との関係 ----

	@Test
	void postedCardHasDefaultsAndPostIgnoresDescriptionAndPriority() throws Exception {
		mockMvc.perform(post("/api/cards").contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"登録\",\"listId\":\"todo\",\"description\":\"無視\",\"priority\":\"high\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.description").value(""))
				.andExpect(jsonPath("$.priority").value("medium"));

		mockMvc.perform(get("/api/cards"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].description").value(""))
				.andExpect(jsonPath("$[0].priority").value("medium"));
	}

	// ---- 補助(PUT の送信は putJson に統一) ----

	private ResultActions putJson(String url, String json) throws Exception {
		return mockMvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions move(long id, int index) throws Exception {
		return putJson("/api/cards/" + id + "/position", "{\"position\":" + index + "}");
	}

	private static String json(String title, String description, String dueDate, String priority, String listId) {
		String due = dueDate == null ? "null" : "\"" + dueDate + "\"";
		return "{\"title\":" + quote(title) + ",\"description\":" + quote(description) + ",\"dueDate\":" + due
				+ ",\"priority\":\"" + priority + "\",\"listId\":\"" + listId + "\"}";
	}

	private static String quote(String text) {
		return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
	}

	/** 古い created_at と updated_at(OLD)で、カードを直接登録する。 */
	private long insert(String title, String listId, int position) {
		return jdbcClient.sql("""
				insert into cards (title, list_id, due_date, position, created_at, updated_at)
				values (:title, :listId, :dueDate, :position, :ts, :ts)
				returning id
				""")
				.param("title", title)
				.param("listId", listId)
				.param("dueDate", (LocalDate) null, Types.DATE)
				.param("position", position)
				.param("ts", OLD)
				.query(Long.class)
				.single();
	}

	private Map<String, Object> row(long id) {
		return jdbcClient.sql("""
				select title, list_id, due_date, position, description, priority from cards where id = :id
				""")
				.param("id", id)
				.query().singleRow();
	}

	private OffsetDateTime updatedAt(long id) {
		return jdbcClient.sql("select updated_at from cards where id = :id")
				.param("id", id).query(OffsetDateTime.class).single();
	}

	private OffsetDateTime createdAt(long id) {
		return jdbcClient.sql("select created_at from cards where id = :id")
				.param("id", id).query(OffsetDateTime.class).single();
	}

	/** その列の「id:position」を、表示順(position、id)で返す。 */
	private List<String> positionsOf(String listId) {
		return jdbcClient.sql("select id || ':' || position from cards where list_id = :l order by position, id")
				.param("l", listId).query(String.class).list();
	}

	private List<Long> order(String listId) {
		return jdbcClient.sql("select id from cards where list_id = :l order by position, id")
				.param("l", listId).query(Long.class).list();
	}

	private List<Integer> positions(String listId) {
		return jdbcClient.sql("select position from cards where list_id = :l order by position, id")
				.param("l", listId).query(Integer.class).list();
	}

	private ResultActions moveTo(long id, int index, String listId) throws Exception {
		return putJson("/api/cards/" + id + "/position",
				"{\"position\":" + index + ",\"listId\":\"" + listId + "\"}");
	}

	/** すべてのカードの「id:list_id:position:updated_at」を、id 順で返す。変化がないことの確認に使う。 */
	private List<String> snapshot() {
		return jdbcClient.sql("select id || ':' || list_id || ':' || position || ':' || updated_at from cards order by id")
				.query(String.class).list();
	}

	private long count() {
		return jdbcClient.sql("select count(*) from cards").query(Long.class).single();
	}
}
