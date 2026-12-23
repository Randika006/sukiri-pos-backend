package com.sukiri.pos.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sukiri.pos.TestUsers;
import com.sukiri.pos.dto.request.UserUpdateRequest;
import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/** Threads need committed data, so the two users stay in the test database as inactive records. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LastAdminConcurrencyTests {

	@Autowired
	private UserService service;

	@Autowired
	private UserRepository users;

	@Autowired
	private JdbcTemplate jdbc;

	private User first;

	private User second;

	@BeforeEach
	void addTwoAdmins() {
		jdbc.update("UPDATE users SET active = FALSE");
		first = users.save(TestUsers.create("First Admin", Role.ADMIN));
		second = users.save(TestUsers.create("Second Admin", Role.ADMIN));
	}

	@AfterEach
	void deactivate() {
		jdbc.update("UPDATE users SET active = FALSE WHERE id IN (?, ?)", first.getId(), second.getId());
	}

	@Test
	void twoAdminsCannotDeactivateEachOtherAtTheSameMoment() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		List<Object> results = new ArrayList<>();
		try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
			List<Future<Object>> futures = List.of(threads.submit(() -> deactivate(first, second, start)),
					threads.submit(() -> deactivate(second, first, start)));
			start.countDown();
			for (Future<Object> future : futures) {
				results.add(future.get());
			}
		}

		assertThat(results).filteredOn(UserResponse.class::isInstance).hasSize(1);
		assertThat(results).filteredOn(ApiException.class::isInstance)
			.singleElement()
			.extracting(exception -> ((ApiException) exception).getCode())
			.isEqualTo(ErrorCode.LAST_ADMIN);
	}

	private Object deactivate(User actor, User target, CountDownLatch start) throws InterruptedException {
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(actor));
		start.await();
		try {
			return service.update(target.getId(),
					new UserUpdateRequest(target.getFullName(), Role.ADMIN, false, target.getVersion()));
		}
		catch (ApiException exception) {
			return exception;
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

}
