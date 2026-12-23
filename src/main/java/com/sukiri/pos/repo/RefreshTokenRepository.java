package com.sukiri.pos.repo;

import com.sukiri.pos.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	@Query("""
			select t from RefreshToken t join fetch t.user u
			where t.id = :id and t.revokedAt is null and t.expiresAt > :now and u.active = true""")
	Optional<RefreshToken> findValid(Long id, Instant now);

	@Query("""
			select t from RefreshToken t join fetch t.user u
			where t.tokenHash = :hash and t.revokedAt is null and t.expiresAt > :now and u.active = true""")
	Optional<RefreshToken> findValidByHash(String hash, Instant now);

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.tokenHash = :hash and t.revokedAt is null")
	void revokeByHash(String hash, Instant now);

	@Modifying
	@Query("update RefreshToken t set t.revokedAt = :now where t.user.id = :userId and t.revokedAt is null")
	void revokeAllOfUser(Long userId, Instant now);

	@Modifying
	@Query("delete from RefreshToken t where t.expiresAt < :now")
	void deleteExpired(Instant now);

}
