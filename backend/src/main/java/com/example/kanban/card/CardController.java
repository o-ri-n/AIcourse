package com.example.kanban.card;

import java.util.List;
import java.util.Optional;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** カードの読み取り、登録、更新、削除の API。仕様は API_DESIGN.md を参照。 */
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

	/**
	 * POST /api/cards: カードを1件登録する(API_DESIGN.md の「9」)。
	 * 成功時は 201 と、登録したカード1件を返す。Location には、そのカードの取得 URL を入れる。
	 * 入力が不正な場合、壊れた JSON、本文なしは 400。JSON 以外の Content-Type は 415。
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Card> create(@RequestBody CreateCardRequest request) {
		Card card = cardService.create(
				request.titleAsString(), request.listIdAsString(), request.dueDateAsString());
		// リクエストの URL(クエリ文字列を除く)に /{id} を付けて組み立てる。ホスト名やポート番号は固定しない
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{id}")
				.buildAndExpand(card.id())
				.toUri();
		return ResponseEntity.created(location).body(card);
	}

	/**
	 * PUT /api/cards/{id}: カードの内容と列を更新する(API_DESIGN.md の「10.2」)。
	 * 成功時は 200 と更新後のカード1件を返す。不正な入力は 400、該当のカードがなければ 404。
	 */
	@PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public Card update(@PathVariable long id, @RequestBody UpdateCardRequest request) {
		return cardService.update(id, request.titleAsString(), request.descriptionAsString(),
				request.dueDateAsString(), request.priorityAsString(), request.listIdAsString());
	}

	/**
	 * PUT /api/cards/{id}/position: カードを表示順の指定の位置に動かす(API_DESIGN.md の「10.3」)。
	 * listId を省略すると、同じ列の中で動かす。現在の列と異なる listId を指定すると、その列へ移動する(Issue #17)。
	 * 成功時は 200 と、動かしたカード1件を返す。
	 */
	@PutMapping(value = "/{id}/position", consumes = MediaType.APPLICATION_JSON_VALUE)
	public Card move(@PathVariable long id, @RequestBody MoveCardRequest request) {
		// listId の省略(キーがない)は、従来どおりの 2 引数。明示的な null と文字列以外は、ここで 400 になる
		Optional<String> listId = request.listIdOrAbsent();
		if (listId.isEmpty()) {
			return cardService.move(id, request.positionAsLong());
		}
		return cardService.move(id, request.positionAsLong(), listId.get());
	}

	/**
	 * DELETE /api/cards/{id}: カードを削除する(物理削除。API_DESIGN.md の「11」)。
	 * 成功時は 204(本文なし)。該当のカードがなければ 404、id が整数でなければ 400。
	 */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long id) {
		cardService.delete(id);
	}

	/** GET /api/cards/{id} */
	@GetMapping("/{id}")
	public Card findById(@PathVariable long id) {
		return cardService.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}
}
