package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Category;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	@Query("select c from Category c where :includeInactive = true or c.active = true order by c.sortOrder, c.name")
	List<Category> findAllInOrder(boolean includeInactive);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Category c where c.id = :id")
	Optional<Category> findByIdForUpdate(Long id);

	boolean existsByNameAndActiveTrueAndIdNot(String name, Long id);

}
