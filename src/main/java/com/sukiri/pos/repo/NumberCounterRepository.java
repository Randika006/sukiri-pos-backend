package com.sukiri.pos.repo;

import com.sukiri.pos.entity.NumberCounter;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface NumberCounterRepository extends JpaRepository<NumberCounter, String> {

	/** Take this lock last, because every till needs it. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from NumberCounter c where c.name = :name")
	NumberCounter findForUpdate(String name);

}
