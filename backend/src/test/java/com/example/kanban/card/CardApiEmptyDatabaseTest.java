package com.example.kanban.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/**
 * DB に cards のデータが1件もない場合の API のテスト。本物の Controller、Service、Repository、PostgreSQL を通す。
 *
 * <p>通常の実行ではスキップする。テスト専用 DB(kanban_test、cards は空)で、明示的に実行する。
 * 実行方法は、README.md の「テストの実行」の「空 DB 専用テスト」を参照する。必要な環境変数は次の2つ。
 * <ul>
 * <li>RUN_EMPTY_DB_TEST=true : このテストの実行を許可する(第1層)</li>
 * <li>DB_NAME=kanban_test : 接続先をテスト専用 DB にする</li>
 * </ul>
 *
 * <p>安全対策は3層ある。
 * <ol>
 * <li>第1層: RUN_EMPTY_DB_TEST が true でなければスキップする。</li>
 * <li>第2層: DB_NAME が kanban_test で、かつ実際の接続先(current_database())も kanban_test であることを
 * 確認する。違えば、スキップではなく失敗させる。</li>
 * <li>第3層: cards の件数が 0 であることを確認する。0 でなければ失敗させる。データの削除や更新はしない。</li>
 * </ol>
 *
 * <p>このクラスは、DB に書き込まない(SELECT と GET のみ)。
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_EMPTY_DB_TEST", matches = "true")
class CardApiEmptyDatabaseTest {

	private static final String TEST_DATABASE = "kanban_test";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	/** 接続先がテスト専用 DB であり、cards が空であることを、テストの前に毎回確認する。 */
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
		long count = jdbcClient.sql("select count(*) from cards")
				.query(Long.class)
				.single();
		assertThat(count)
				.as("%s の cards は空でなければならない(データは削除しない)", TEST_DATABASE)
				.isZero();
	}

	@Test
	void returnsEmptyArrayWithoutListId() throws Exception {
		mockMvc.perform(get("/api/cards"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().string("[]"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "todo", "doing", "done" })
	void returnsEmptyArrayForEachListId(String listId) throws Exception {
		mockMvc.perform(get("/api/cards?listId=" + listId))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().string("[]"));
	}
}
