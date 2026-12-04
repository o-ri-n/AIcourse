package com.example.kanban.card;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** カードの取得に関する処理。listId の検証を行い、Repository に処理を渡す。 */
@Service
public class CardService {

	/** listId として有効な値。cards テーブルの list_id の CHECK 制約と同じ3つ。 */
	private static final Set<String> VALID_LIST_IDS = Set.of("todo", "doing", "done");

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

	/** 指定した id のカードを返す。該当がなければ空を返す。 */
	public Optional<Card> findById(long id) {
		return cardRepository.findById(id);
	}
}
