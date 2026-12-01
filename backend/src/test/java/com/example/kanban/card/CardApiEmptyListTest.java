package com.example.kanban.card;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** カードが0件の場合のテスト。Repository をモックにするため、DB のデータは使わず、変更もしない。 */
@WebMvcTest(CardController.class)
class CardApiEmptyListTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private CardRepository cardRepository;

	@Test
	void returnsEmptyArrayWhenThereAreNoCards() throws Exception {
		when(cardRepository.findAll()).thenReturn(List.of());

		mockMvc.perform(get("/api/cards"))
				.andExpect(status().isOk())
				.andExpect(content().string("[]"));
	}
}
