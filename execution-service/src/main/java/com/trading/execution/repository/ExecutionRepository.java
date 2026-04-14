package com.trading.execution.repository;

import com.trading.execution.domain.Execution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * JPA Repository for Execution entity.
 * Handles CRUD operations and batch persistence of execution records.
 */
@Repository
public interface ExecutionRepository extends JpaRepository<Execution, String> {
}
