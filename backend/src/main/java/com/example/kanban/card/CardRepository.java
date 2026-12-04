package com.example.kanban.card;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** cards テーブルからカードを読み取る。データは変更しない(SELECT のみ)。 */
@Repository
public class CardRepository {

	private static final String SELECT_CARDS = """
			select id, title, list_id, due_date, position, created_at, updated_at
			from cards
			""";

	private final JdbcClient jdbcClient;

	public CardRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	/** すべてのカードを、列の順(todo, doing, done)、position、id の順で返す。 */
	public List<Card> findAll() {
		return jdbcClient.sql(SELECT_CARDS + """
				order by case list_id when 'todo' then 1 when 'doing' then 2 when 'done' then 3 end,
				         position, id
				""")
				.query(CardRepository::toCard)
				.list();
	}

	/**
	 * 指定した列のカードを、position、id の順で返す。該当がなければ空の一覧を返す。
	 * listId の値の検証は行わない(呼び出す側で検証済みであること)。
	 */
	public List<Card> findByListId(String listId) {
		return jdbcClient.sql(SELECT_CARDS + """
				where list_id = :listId
				order by position, id
				""")
				.param("listId", listId)
				.query(CardRepository::toCard)
				.list();
	}

	/** 指定した id のカードを返す。該当がなければ空を返す。 */
	public Optional<Card> findById(long id) {
		return jdbcClient.sql(SELECT_CARDS + "where id = :id")
				.param("id", id)
				.query(CardRepository::toCard)
				.optional();
	}

	/** 検索結果の1行を Card に変換する。 */
	private static Card toCard(ResultSet row, int rowNumber) throws SQLException {
		return new Card(
				row.getLong("id"),
				row.getString("title"),
				row.getString("list_id"),
				row.getObject("due_date", LocalDate.class),
				row.getInt("position"),
				row.getObject("created_at", OffsetDateTime.class).toInstant(),
				row.getObject("updated_at", OffsetDateTime.class).toInstant());
	}
}
