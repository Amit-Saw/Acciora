package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.RiderOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {

}
