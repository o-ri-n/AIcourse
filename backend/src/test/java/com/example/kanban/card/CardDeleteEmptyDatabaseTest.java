package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * DELETE /api/cards/{id} を、実際の PostgreSQL で確認するテスト(Issue #19)。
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
 * <p>このクラスは、テストの中で登録したカードだけを、API を通して削除する。クラスの @Transactional により、
 * 各テストの終了時にロールバックされ、kanban_test は空のまま残る。TRUNCATE、DROP は使わない。
 * ロールバックしても、IDENTITY の番号は進む。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_EMPTY_DB_TEST", matches = "true")
class CardDeleteEmptyDatabaseTest {

	private static final String TEST_DATABASE = "kanban_test";

	/** テストで登録するカードの created_at と updated_at。削除で、他のカードの値が変わらないことを確認する。 */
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

	@Test
	void deleteRemovesTheRowFromTheTable() throws Exception {
		long id = insert("削除する", "todo", 0);

		mockMvc.perform(delete("/api/cards/" + id)).andExpect(status().isNoContent());

		assertThat(count()).isZero(); // 物理削除: 行そのものがなくなる
		mockMvc.perform(get("/api/cards/" + id)).andExpect(status().isNotFound());
	}

	/** 列の先頭(0)、中間(1)、末尾(2)のどれを削除しても、残りが順序を保って連番になる。 */
	@ParameterizedTest
	@ValueSource(ints = { 0, 1, 2 })
	void deleteRenumbersTheSameListKeepingOrder(int index) throws Exception {
		List<Long> ids = new ArrayList<>(List.of(
				insert("a", "todo", 0), insert("b", "todo", 1), insert("c", "todo", 2)));
		long target = ids.remove(index);

		mockMvc.perform(delete("/api/cards/" + target)).andExpect(status().isNoContent());

		assertThat(positionsOf("todo")).containsExactly(ids.get(0) + ":0", ids.get(1) + ":1");
	}

	@Test
	void deleteDoesNotChangeOtherListsOrUpdatedAt() throws Exception {
		// 削除する列(todo)は欠番と重複がある。他の列は、欠番があっても、そのまま残ることを確認する
		long first = insert("t1", "todo", 3);
		long target = insert("t2", "todo", 3);
		long last = insert("t3", "todo", 8);
		long doing = insert("p1", "doing", 4);
		long done = insert("d1", "done", 7);

		mockMvc.perform(delete("/api/cards/" + target)).andExpect(status().isNoContent());

		assertThat(positionsOf("todo")).containsExactly(first + ":0", last + ":1");
		assertThat(positionsOf("doing")).containsExactly(doing + ":4");
		assertThat(positionsOf("done")).containsExactly(done + ":7");
		assertThat(List.of(updatedAt(first), updatedAt(last), updatedAt(doing), updatedAt(done)))
				.allSatisfy(updatedAt -> assertThat(updatedAt).isEqualTo(OLD));
	}

	@Test
	void deletingTheSameCardTwiceReturns404AndChangesNothing() throws Exception {
		long target = insert("a", "todo", 0);
		insert("b", "todo", 1);
		mockMvc.perform(delete("/api/cards/" + target)).andExpect(status().isNoContent());
		List<String> before = snapshot();

		mockMvc.perform(delete("/api/cards/" + target)).andExpect(status().isNotFound());

		assertThat(snapshot()).isEqualTo(before);
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1", "9223372036854775807" })
	void deleteMissingIdReturns404AndChangesNothing(String id) throws Exception {
		insert("a", "todo", 5);
		List<String> before = snapshot();

		mockMvc.perform(delete("/api/cards/" + id)).andExpect(status().isNotFound());

		assertThat(snapshot()).isEqualTo(before);
	}

	@Test
	void deleteWithNonIntegerIdReturns400AndChangesNothing() throws Exception {
		insert("a", "todo", 5);
		List<String> before = snapshot();

		mockMvc.perform(delete("/api/cards/abc")).andExpect(status().isBadRequest());

		assertThat(snapshot()).isEqualTo(before);
	}

	/** 古い created_at と updated_at(OLD)で、カードを直接登録する。 */
	private long insert(String title, String listId, int position) {
		return jdbcClient.sql("""
				insert into cards (title, list_id, position, created_at, updated_at)
				values (:title, :listId, :position, :ts, :ts)
				returning id
				""")
				.param("title", title)
				.param("listId", listId)
				.param("position", position)
				.param("ts", OLD)
				.query(Long.class)
				.single();
	}

	/** その列の「id:position」を、表示順(position、id)で返す。 */
	private List<String> positionsOf(String listId) {
		return jdbcClient.sql("select id || ':' || position from cards where list_id = :l order by position, id")
				.param("l", listId).query(String.class).list();
	}

	private OffsetDateTime updatedAt(long id) {
		return jdbcClient.sql("select updated_at from cards where id = :id")
				.param("id", id).query(OffsetDateTime.class).single();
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
