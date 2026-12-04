package com.example.kanban.card;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** カードの読み取り API。仕様は API_DESIGN.md を参照。 */
@RestController
@RequestMapping("/api/cards")
public class CardController {

	private final CardService cardService;

	public CardController(CardService cardService) {
		this.cardService = cardService;
	}

	/**
	 * GET /api/cards、GET /api/cards?listId=...
	 * 全パラメータを MultiValueMap で受け取り、listId の値(指定なしは null)を Service に渡す。
	 * 繰り返しの指定や空文字を区別できるようにするため。listId 以外のパラメータは無視する。
	 */
	@GetMapping
	public List<Card> findAll(@RequestParam MultiValueMap<String, String> params) {
		return cardService.findAll(params.get("listId"));
	}

	/** GET /api/cards/{id} */
	@GetMapping("/{id}")
	public Card findById(@PathVariable long id) {
		return cardService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}
}
