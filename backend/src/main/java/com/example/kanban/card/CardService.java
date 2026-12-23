package com.example.kanban.card;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** カードの取得、登録、更新、削除に関する処理。入力の検証を行い、Repository に処理を渡す。 */
@Service
public class CardService {

	/** listId として有効な値。cards テーブルの list_id の CHECK 制約と同じ3つ。 */
	private static final Set<String> VALID_LIST_IDS = Set.of("todo", "doing", "done");

	/** priority として有効な値。cards テーブルの priority の CHECK 制約と同じ3つ。 */
	private static final Set<String> VALID_PRIORITIES = Set.of("low", "medium", "high");

	/** dueDate の形式。半角数字で、年4桁-月2桁-日2桁(符号や5桁以上の年、時刻は不可)。 */
	private static final Pattern DUE_DATE_FORMAT = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

	private final CardRepository cardRepository;

	public CardService(CardRepository cardRepository) {
		this.cardRepository = cardRepository;
	}

	/**
	 * listId の指定に応じてカードを返す。
	 * <ul>
	 * <li>null(指定なし): すべてのカード</li>
	 * <li>有効な値(todo / doing / done)が1つだけ: その列のカード</li>
	 * <li>上記以外(空のリスト、複数指定、空文字、大文字、前後の空白、不明な値): 400。Repository は呼ばない</li>
	 * </ul>
	 * 値の比較は完全一致で、trim や大文字小文字の変換はしない。
	 */
	public List<Card> findAll(List<String> listIds) {
		if (listIds == null) {
			return cardRepository.findAll();
		}
		if (listIds.size() != 1 || !isValidListId(listIds.get(0))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return cardRepository.findByListId(listIds.get(0));
	}

	/** 有効な listId か。null は不正(Set.of の contains は null を渡すと例外になるため、先に確認する)。 */
	private static boolean isValidListId(String listId) {
		return listId != null && VALID_LIST_IDS.contains(listId);
	}

	/**
	 * カードを登録して、登録したカードを返す。API_DESIGN.md の「9」を参照。
	 * すべての入力が正しい場合だけ Repository を呼ぶ。1つでも不正なら 400 とし、Repository は呼ばない。
	 * <ul>
	 * <li>title: null は不正。NUL 文字(U+0000)を含む場合も不正(PostgreSQL の TEXT に保存できないため)。
	 * 前後の空白(全角スペース、タブなどを含む)を除いた結果が空なら不正。
	 * 除いた後の値を保存する。文字数の上限はない。</li>
	 * <li>listId: todo / doing / done の完全一致だけ有効(GET と同じ検証)。</li>
	 * <li>dueDate: null は期限なし。値がある場合は、実在する YYYY-MM-DD だけ有効。</li>
	 * </ul>
	 * position、id、日時は、Repository とデータベースが決める。
	 */
	public Card create(String title, String listId, String dueDate) {
		if (title == null || title.indexOf('\u0000') >= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		String strippedTitle = title.strip();
		if (strippedTitle.isEmpty() || !isValidListId(listId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		LocalDate parsedDueDate = parseDueDate(dueDate);
		return cardRepository.insert(strippedTitle, listId, parsedDueDate);
	}

	/**
	 * dueDate の文字列を LocalDate に変換する。null は null(期限なし)を返す。
	 * 空文字、前後の空白、桁の不足、時刻付き、実在しない日付(例: 2026-02-30)は 400。
	 * PostgreSQL の DATE では扱えない年0000も 400(過去の日付そのものは有効)。
	 */
	private static LocalDate parseDueDate(String dueDate) {
		if (dueDate == null) {
			return null;
		}
		if (!DUE_DATE_FORMAT.matcher(dueDate).matches()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		LocalDate date;
		try {
			date = LocalDate.parse(dueDate); // 厳密な ISO 形式。実在しない日付は例外になる
		} catch (DateTimeException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		if (date.getYear() < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return date;
	}

	/**
	 * カードの内容と列を更新して、更新後のカードを返す。API_DESIGN.md の「10.2」を参照する。
	 * 入力のチェック(400)を、カードの存在の確認(404)より先に行う。1つでも不正なら Repository は呼ばない。
	 * <ul>
	 * <li>title、listId、dueDate: 登録(create)と同じ規則。</li>
	 * <li>description: null は不正。NUL 文字(U+0000)を含む場合も不正。空文字は有効。前後の空白は取り除かない。</li>
	 * <li>priority: low / medium / high の完全一致だけ有効。</li>
	 * </ul>
	 * 該当の id のカードがなければ 404。
	 */
	public Card update(long id, String title, String description, String dueDate, String priority, String listId) {
		if (title == null || title.indexOf('\u0000') >= 0
				|| description == null || description.indexOf('\u0000') >= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		String strippedTitle = title.strip();
		if (strippedTitle.isEmpty() || !isValidListId(listId)
				|| priority == null || !VALID_PRIORITIES.contains(priority)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		LocalDate parsedDueDate = parseDueDate(dueDate);
		return cardRepository.update(id, strippedTitle, description, parsedDueDate, priority, listId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	/**
	 * 同じ列の中で、カードを表示順の index 番目(0 始まり)に動かして、動かしたカードを返す。
	 * API_DESIGN.md の「10.3」を参照する。チェックは、次の順に行い、最初に満たさなかったところで止める。
	 * <ol>
	 * <li>型・必須・負数(400): position が null(欠落、null、整数以外)または負数。</li>
	 * <li>カードの存在(404)。</li>
	 * <li>列のカード数に基づく上限(400): position が、カードのある列のカード数 - 1 を超える。</li>
	 * </ol>
	 */
	public Card move(long id, Long position) {
		return moveInternal(id, position, null);
	}

	/**
	 * listId を指定して、カードを動かす(Issue #17)。API_DESIGN.md の「10.3」を参照する。
	 * listId が null の場合は、省略とは扱わず、400(省略は、2 引数の move で表す。省略と null を区別する)。
	 * <ol>
	 * <li>型・必須・負数・listId の値(400): position が null または負数。listId が todo / doing / done 以外。</li>
	 * <li>カードの存在(404)。</li>
	 * <li>上限(400): 現在の列と同じ列なら、列のカード数 - 1 まで。別の列なら、移動先のカード数まで。</li>
	 * </ol>
	 * 現在の列と同じ列の場合は、同じ列の中の移動(Issue #15)と同じ処理を行う。
	 */
	public Card move(long id, Long position, String listId) {
		if (listId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return moveInternal(id, position, listId);
	}

	/** listIdOrNull が null の場合だけ、listId の省略(2 引数の move)として扱う。 */
	private Card moveInternal(long id, Long position, String listIdOrNull) {
		String listId = listIdOrNull;
		if (position == null || position < 0 || (listId != null && !isValidListId(listId))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		Card card = cardRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (listId == null || listId.equals(card.listId())) {
			if (position > cardRepository.countByListId(card.listId()) - 1) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
			}
			return cardRepository.move(id, position.intValue())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		}
		// 別の列へ移動する。末尾への挿入を許すため、上限は移動先のカード数(空の列は 0 だけ)
		if (position > cardRepository.countByListId(listId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		return cardRepository.moveToList(id, position.intValue(), listId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	/** カードを削除する。該当の id のカードがなければ 404。API_DESIGN.md の「11」を参照する。 */
	public void delete(long id) {
		if (!cardRepository.delete(id)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
	}

	/** 指定した id のカードを返す。該当がなければ空を返す。 */
	public Optional<Card> findById(long id) {
		return cardRepository.findById(id);
	}
}
