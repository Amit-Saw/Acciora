package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.RiderAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RiderAssignmentRepository extends JpaRepository<RiderAssignment, UUID> {

}
