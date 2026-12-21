package com.example.kanban.card;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * cards テーブルへのアクセス。読み取り(SELECT)と、新しいカードの登録(INSERT)を行う。
 * 既存のカードの更新・削除はしない。
 */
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

	/**
	 * 新しいカードを登録し、登録したカードを返す。
	 * position は、登録先の列の最大値 + 1(その列にカードがなければ 0)。算出と登録は1つの SQL 文で行う。
	 * id、created_at、updated_at は、データベースが設定する。
	 * 値の検証(title の空白、listId の値、dueDate の形式)は行わない(呼び出す側で検証済みであること)。
	 * dueDate が null の場合は、期限なしとして登録する。
	 * 同時登録の排他制御はしない(同じ列への同時登録では、position が重複する可能性がある)。
	 */
	public Card insert(String title, String listId, LocalDate dueDate) {
		return jdbcClient.sql("""
				insert into cards (title, list_id, due_date, position)
				select cast(:title as text),
				       cast(:listId as varchar(10)),
				       cast(:dueDate as date),
				       coalesce(max(position), -1) + 1
				from cards
				where list_id = cast(:listId as varchar(10))
				returning id, title, list_id, due_date, position, created_at, updated_at
				""")
				.param("title", title)
				.param("listId", listId)
				.param("dueDate", dueDate, Types.DATE)
				.query(CardRepository::toCard)
				.single();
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
