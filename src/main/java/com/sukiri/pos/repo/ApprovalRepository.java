package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Approval;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRepository extends JpaRepository<Approval, Long> {

}
