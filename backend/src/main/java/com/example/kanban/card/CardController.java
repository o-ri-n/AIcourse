package com.example.kanban.card;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** カードの読み取り API。仕様は API_DESIGN.md を参照。 */
@RestController
@RequestMapping("/api/cards")
public class CardController {

	private final CardRepository cardRepository;

	public CardController(CardRepository cardRepository) {
		this.cardRepository = cardRepository;
	}

	/** GET /api/cards */
	@GetMapping
	public List<Card> findAll() {
		return cardRepository.findAll();
	}

	/** GET /api/cards/{id} */
	@GetMapping("/{id}")
	public Card findById(@PathVariable long id) {
		return cardRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}
}
