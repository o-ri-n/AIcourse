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
import org.springframework.transaction.annotation.Transactional;

/**
 * cards テーブルへのアクセス。読み取り(SELECT)、新しいカードの登録(INSERT)、カードの更新(UPDATE)、
 * カードの削除(DELETE)を行う。
 */
@Repository
public class CardRepository {

	private static final String SELECT_CARDS = """
			select id, title, list_id, due_date, position, description, priority, created_at, updated_at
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
				returning id, title, list_id, due_date, position, description, priority, created_at, updated_at
				""")
				.param("title", title)
				.param("listId", listId)
				.param("dueDate", dueDate, Types.DATE)
				.query(CardRepository::toCard)
				.single();
	}

	/** 指定した列のカードの件数を返す。listId の値の検証は行わない。 */
	public int countByListId(String listId) {
		return jdbcClient.sql("select count(*) from cards where list_id = :listId")
				.param("listId", listId)
				.query(Integer.class)
				.single();
	}

	/**
	 * カードの内容と列を更新し、更新後のカードを返す。該当の id がなければ、何も変更せず、空を返す。
	 * updated_at は now() にする(内容が同じでも更新する)。
	 * 列が変わる場合は、移動先の列の末尾(最大値 + 1。空の列は 0)に置き、移動元の列の position を 0 から振り直す。
	 * カードの更新と振り直しは、1つのトランザクションで行う(途中で失敗したら、すべて取り消す)。
	 * 値の検証は行わない(呼び出す側で検証済みであること)。dueDate が null の場合は、期限なしにする。
	 */
	@Transactional
	public Optional<Card> update(long id, String title, String description, LocalDate dueDate,
			String priority, String listId) {
		Optional<String> oldListId = jdbcClient.sql("select list_id from cards where id = :id")
				.param("id", id)
				.query(String.class)
				.optional();
		if (oldListId.isEmpty()) {
			return Optional.empty();
		}
		Card updated = jdbcClient.sql("""
				update cards
				set title = cast(:title as text),
				    description = cast(:description as text),
				    due_date = cast(:dueDate as date),
				    priority = cast(:priority as varchar(10)),
				    position = case when list_id = cast(:listId as varchar(10)) then position
				                    else (select coalesce(max(position), -1) + 1 from cards
				                          where list_id = cast(:listId as varchar(10))) end,
				    list_id = cast(:listId as varchar(10)),
				    updated_at = now()
				where id = :id
				returning id, title, list_id, due_date, position, description, priority, created_at, updated_at
				""")
				.param("id", id)
				.param("title", title)
				.param("description", description)
				.param("dueDate", dueDate, Types.DATE)
				.param("priority", priority)
				.param("listId", listId)
				.query(CardRepository::toCard)
				.single();
		if (!oldListId.get().equals(listId)) {
			renumber(oldListId.get());
		}
		return Optional.of(updated);
	}

	/**
	 * 同じ列の中で、カードを index 番目(表示順の 0 始まり。position、id の順)に動かし、動かしたカードを返す。
	 * その列の position を 0 から連番に振り直す。動かしたカードだけ updated_at を now() にする。
	 * 該当の id がなければ、何も変更せず、空を返す。index が列の範囲を超える場合は末尾に入れる
	 * (呼び出す側で、範囲を検証済みであること)。振り直しは、1つのトランザクションで行う。
	 */
	@Transactional
	public Optional<Card> move(long id, int index) {
		List<Long> ids = jdbcClient.sql("""
				select id from cards
				where list_id = (select list_id from cards where id = :id)
				order by position, id
				""")
				.param("id", id)
				.query(Long.class)
				.list();
		if (!ids.remove(Long.valueOf(id))) {
			return Optional.empty();
		}
		ids.add(Math.min(index, ids.size()), id);
		for (int i = 0; i < ids.size(); i++) {
			jdbcClient.sql("""
					update cards
					set position = :position,
					    updated_at = case when id = :movedId then now() else updated_at end
					where id = :id
					""")
					.param("position", i)
					.param("movedId", id)
					.param("id", ids.get(i))
					.update();
		}
		return findById(id);
	}

	/**
	 * カードを、別の列(targetListId)の index 番目(移動先の表示順の 0 始まり。position、id の順)に移動し、
	 * 動かしたカードを返す(Issue #17)。該当の id がなければ、何も変更せず、空を返す。
	 * 移動先の列の position を、動かしたカードを含めて 0 から連番に振り直し、移動元の列の position も、
	 * 動かしたカードを除いて 0 から連番に振り直す。動かしたカードだけ、list_id と updated_at(now())を変える。
	 * 他のカードの内容と updated_at は変えない。index が移動先の範囲を超える場合は末尾に入れる
	 * (呼び出す側で、範囲を検証済みであること。targetListId の値も、検証済みであること)。
	 * すべて、1つのトランザクションで行う(途中で失敗したら、移動元と移動先の両方が、変更前のままになる)。
	 * targetListId が現在の列と同じ場合は、同じ列の中の移動(move)と同じ処理にする。
	 */
	@Transactional
	public Optional<Card> moveToList(long id, int index, String targetListId) {
		Optional<String> sourceListId = jdbcClient.sql("select list_id from cards where id = :id")
				.param("id", id)
				.query(String.class)
				.optional();
		if (sourceListId.isEmpty()) {
			return Optional.empty();
		}
		if (sourceListId.get().equals(targetListId)) {
			return move(id, index);
		}
		List<Long> targetIds = jdbcClient.sql("select id from cards where list_id = :listId order by position, id")
				.param("listId", targetListId)
				.query(Long.class)
				.list();
		targetIds.add(Math.min(index, targetIds.size()), id);
		jdbcClient.sql("update cards set list_id = :listId, updated_at = now() where id = :id")
				.param("listId", targetListId)
				.param("id", id)
				.update();
		writePositions(targetIds);
		// 動かしたカードは、すでに移動先の列にあるため、移動元の列の ID の一覧には含まれない
		writePositions(jdbcClient.sql("select id from cards where list_id = :listId order by position, id")
				.param("listId", sourceListId.get())
				.query(Long.class)
				.list());
		return findById(id);
	}

	/**
	 * カードを削除し(物理削除)、削除した列の position を 0 から連番に振り直す(Issue #19)。
	 * 削除した場合は true。該当の id がなければ、何も変更せず、false を返す。
	 * 他の列は変更せず、振り直すカードの updated_at も変えない。
	 * 削除と振り直しは、1つのトランザクションで行う(途中で失敗したら、すべて取り消す)。
	 */
	@Transactional
	public boolean delete(long id) {
		Optional<String> listId = jdbcClient.sql("delete from cards where id = :id returning list_id")
				.param("id", id)
				.query(String.class)
				.optional();
		listId.ifPresent(this::renumber);
		return listId.isPresent();
	}

	/** ids の順に、position を 0 から連番にする。updated_at は変えない。 */
	private void writePositions(List<Long> ids) {
		for (int i = 0; i < ids.size(); i++) {
			jdbcClient.sql("update cards set position = :position where id = :id")
					.param("position", i)
					.param("id", ids.get(i))
					.update();
		}
	}

	/** 指定した列のカードの position を、position、id の順に、0 から連番に振り直す。updated_at は変えない。 */
	private void renumber(String listId) {
		jdbcClient.sql("""
				update cards c
				set position = r.new_position
				from (select id, row_number() over (order by position, id) - 1 as new_position
				      from cards where list_id = :listId) r
				where c.id = r.id and c.position <> r.new_position
				""")
				.param("listId", listId)
				.update();
	}

	/** 検索結果の1行を Card に変換する。 */
	private static Card toCard(ResultSet row, int rowNumber) throws SQLException {
		return new Card(
				row.getLong("id"),
				row.getString("title"),
				row.getString("list_id"),
				row.getObject("due_date", LocalDate.class),
				row.getInt("position"),
				row.getString("description"),
				row.getString("priority"),
				row.getObject("created_at", OffsetDateTime.class).toInstant(),
				row.getObject("updated_at", OffsetDateTime.class).toInstant());
	}
}
