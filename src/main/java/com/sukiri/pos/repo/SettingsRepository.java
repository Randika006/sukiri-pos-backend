package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Settings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** The table always holds exactly one row. */
public interface SettingsRepository extends JpaRepository<Settings, Long> {

	@Query("select s from Settings s")
	Settings findCurrent();

	/** Must be the first read of the settings in the transaction. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from Settings s")
	Settings findCurrentForUpdate();

}
