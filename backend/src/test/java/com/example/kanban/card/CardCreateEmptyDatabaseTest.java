package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * カードが1件もない DB で、POST /api/cards の position(空の列は 0、次は 1…)を確認するテスト。
 * 本物の Controller、Service、Repository、PostgreSQL を通す。
 *
 * <p>通常の実行ではスキップする。テスト専用 DB(kanban_test、cards は空)で、明示的に実行する。
 * 必要な環境変数は、CardApiEmptyDatabaseTest と同じ次の2つ。
 * <ul>
 * <li>RUN_EMPTY_DB_TEST=true : このテストの実行を許可する(第1層)</li>
 * <li>DB_NAME=kanban_test : 接続先をテスト専用 DB にする</li>
 * </ul>
 *
 * <p>安全対策は、CardApiEmptyDatabaseTest と同じ3層である。
 * <ol>
 * <li>第1層: RUN_EMPTY_DB_TEST が true でなければスキップする。</li>
 * <li>第2層: DB_NAME が kanban_test で、かつ実際の接続先(current_database())も kanban_test であることを
 * 確認する。違えば、スキップではなく失敗させる。</li>
 * <li>第3層: cards の件数が 0 であることを確認する。0 でなければ失敗させる。</li>
 * </ol>
 * 3層の確認は、各テストの前(@BeforeEach)に行う。確認に失敗した場合は、テストの本体(POST)は実行されず、
 * 何も登録されない。
 *
 * <p>このクラスは、DB に書き込む(POST で登録する)が、クラスの @Transactional により、各テストの終了時に
 * ロールバックされる。kanban_test は空のまま残る。DELETE、TRUNCATE、DROP は使わない。
 * ロールバックしても、自動採番(IDENTITY)の番号は進む。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_EMPTY_DB_TEST", matches = "true")
class CardCreateEmptyDatabaseTest {

	private static final String TEST_DATABASE = "kanban_test";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	/** 接続先がテスト専用 DB であり、cards が空であることを、テストの前に毎回確認する(登録の前に行う)。 */
	@BeforeEach
	void verifyConnectedToEmptyTestDatabase() {
		// 第2層: 環境変数と、実際の接続先の両方を確認する(どちらも、違えば失敗)
		assertThat(System.getenv("DB_NAME"))
				.as("環境変数 DB_NAME は %s でなければならない", TEST_DATABASE)
				.isEqualTo(TEST_DATABASE);
		String actualDatabase = jdbcClient.sql("select current_database()")
				.query(String.class)
				.single();
		assertThat(actualDatabase)
				.as("実際の接続先のデータベースは %s でなければならない", TEST_DATABASE)
				.isEqualTo(TEST_DATABASE);

		// 第3層: 接続先を確認してから、件数を確認する(0 でなければ失敗。データは変更しない)
		assertThat(countCards())
				.as("%s の cards は空でなければならない(データは削除しない)", TEST_DATABASE)
				.isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = { "todo", "doing", "done" })
	void firstCardInEmptyColumnHasPositionZeroThenOneThenTwo(String listId) throws Exception {
		assertThat(postAndGetPosition(listId, "テスト: 1件目")).isEqualTo(0); // 空の列は 0
		assertThat(postAndGetPosition(listId, "テスト: 2件目")).isEqualTo(1); // 同じ列の次は 1
		assertThat(postAndGetPosition(listId, "テスト: 3件目")).isEqualTo(2);

		// DB でも、この列に 0, 1, 2 の3件だけがある(他の列には登録していない)
		assertThat(positionsOf(listId)).containsExactly(0, 1, 2);
		assertThat(countCards()).isEqualTo(3);
	}

	@Test
	void eachEmptyColumnStartsFromZeroIndependently() throws Exception {
		assertThat(postAndGetPosition("todo", "テスト: todo 1")).isEqualTo(0);
		assertThat(postAndGetPosition("done", "テスト: done 1")).isEqualTo(0); // 他の列に登録済みでも 0
		assertThat(postAndGetPosition("todo", "テスト: todo 2")).isEqualTo(1);
		assertThat(postAndGetPosition("done", "テスト: done 2")).isEqualTo(1);
		assertThat(postAndGetPosition("doing", "テスト: doing 1")).isEqualTo(0); // 空のままの列も 0

		assertThat(positionsOf("todo")).containsExactly(0, 1);
		assertThat(positionsOf("doing")).containsExactly(0);
		assertThat(positionsOf("done")).containsExactly(0, 1);
		assertThat(countCards()).isEqualTo(5);
	}

	@Test
	void responseOfFirstCardInEmptyDatabaseHasPositionZero() throws Exception {
		mockMvc.perform(post("/api/cards")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"テスト: 空の DB\",\"listId\":\"doing\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.listId").value("doing"))
				.andExpect(jsonPath("$.position").value(0))
				// 期限なし: dueDate という項目が存在し、かつ、その値が null である(欠落とは区別する)
				.andExpect(jsonPath("$.dueDate").hasJsonPath())
				.andExpect(jsonPath("$.dueDate").value(nullValue()));
	}

	/** POST で登録し(201 を確認)、応答の position を返す。 */
	private int postAndGetPosition(String listId, String title) throws Exception {
		String body = mockMvc.perform(post("/api/cards")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"" + title + "\",\"listId\":\"" + listId + "\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		return JsonPath.read(body, "$.position");
	}

	/** DB に保存された、その列の position を、小さい順に返す。 */
	private List<Integer> positionsOf(String listId) {
		return jdbcClient.sql("select position from cards where list_id = :listId order by position")
				.param("listId", listId)
				.query(Integer.class)
				.list();
	}

	private long countCards() {
		return jdbcClient.sql("select count(*) from cards").query(Long.class).single();
	}
}
