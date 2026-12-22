package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.DispatchJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DispatchJobRepository extends JpaRepository<DispatchJob, UUID> {

}
