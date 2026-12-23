package com.sukiri.pos.repo;

import com.sukiri.pos.entity.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

	/** Capital and small letters count as the same. */
	Optional<User> findByUsername(String username);

	boolean existsByUsername(String username);

	@Query("select u from User u order by u.active desc, u.fullName, u.id")
	List<User> findAllInOrder();

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdForUpdate(Long id);

	/** Locks in id order, so that two admins cannot remove each other at the same moment. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.active = true and u.role = com.sukiri.pos.entity.Role.ADMIN order by u.id")
	List<User> findActiveAdminsForUpdate();

}
