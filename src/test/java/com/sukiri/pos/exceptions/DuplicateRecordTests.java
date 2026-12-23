package com.sukiri.pos.exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Unit;
import com.sukiri.pos.repo.IngredientRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Two requests can both pass the name check. The database then refuses the second, and the user may try again. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DuplicateRecordTests {

	@Autowired
	private IngredientRepository ingredients;

	@Test
	void aDuplicateFoundByTheDatabaseCanBeRetried() {
		String name = "Duplicate " + UUID.randomUUID();
		ingredients.saveAndFlush(ingredient(name));

		DataIntegrityViolationException exception = catchThrowableOfType(DataIntegrityViolationException.class,
				() -> ingredients.saveAndFlush(ingredient(name)));

		assertThat(exception).isNotNull();
		ProblemDetail problem = (ProblemDetail) new GlobalExceptionHandler().handleIntegrity(exception).getBody();
		assertThat(problem.getStatus()).isEqualTo(409);
		assertThat(problem.getProperties()).containsEntry("code", ErrorCode.CONCURRENT_UPDATE);
	}

	private static Ingredient ingredient(String name) {
		Ingredient ingredient = new Ingredient();
		ingredient.setName(name);
		ingredient.setUnit(Unit.GRAM);
		ingredient.setLowStockLevel(BigDecimal.ZERO);
		return ingredient;
	}

}
