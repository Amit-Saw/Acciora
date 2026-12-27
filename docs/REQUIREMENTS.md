
# Acciora — Software Requirements Specification

## 1. Document Purpose

This document defines the authoritative functional and non-functional requirements for Acciora.

The checklists below define acceptance criteria, not current verification results. See [PLAN.md](PLAN.md) for implemented features and dated evidence; this specification does not assert that every criterion has passed.

It establishes:

- Product objectives.
- Application scope.
- Mandatory evaluation requirements.
- User roles and permissions.
- Business rules.
- Domain invariants.
- Functional behavior.
- Failure scenarios.
- Boundary conditions.
- Acceptance criteria.
- Performance expectations.
- Evaluation readiness requirements.

All implementation decisions must remain consistent with this document.

The agent must not modify business requirements to accommodate implementation limitations.

Any material change to an approved requirement requires explicit project owner authorization.

Technical implementation details are maintained in `ARCHITECTURE.md`.

Exact external interface specifications are maintained in `API_CONTRACT.md`.

Testing procedures and verification strategies are maintained in `TESTING.md`.

---

## 2. Product Overview

### 2.1 Product Identity

| Property | Description |
|---|---|
| Application name | Acciora |
| Original problem statement | Tomato Live |
| Product category | Real-time food delivery and dispatch platform |
| Primary objective | Reliable concurrent order fulfillment |
| Secondary objective | Real-time visibility and AI-assisted support |
| Target operating environment | City-scale food delivery |
| Target workload | 50,000 orders per day |

### 2.2 Problem Description

A city-scale food delivery platform must coordinate customers, restaurants, riders, payments, and operational support while processing concurrent requests and frequent location updates.

The platform must address the following challenges:

- Concurrent order creation.
- Duplicate client requests.
- Reliable order lifecycle management.
- Asynchronous rider assignment.
- Limited rider capacity.
- Concurrent offer acceptance.
- Expired rider offers.
- Frequent rider location updates.
- Offline rider detection.
- Real-time delivery tracking.
- Duplicate and fraudulent payment events.
- Accurate delivery estimates.
- AI-assisted customer support grounded in application data.
- Operational visibility into delayed deliveries.

Acciora must demonstrate these capabilities through actual application behavior rather than simulated API responses.

### 2.3 Product Priorities

The implementation priorities are:

1. Correctness and business invariants.
2. Concurrency safety.
3. Mandatory evaluation compatibility.
4. Security and authorization.
5. Reliable asynchronous processing.
6. Comprehensive automated verification.
7. Real-time tracking.
8. Genuine AI integration.
9. Functional frontend workflows.
10. Performance optimization.
11. Optional enhancements.

Visual polish must not take precedence over incomplete mandatory backend requirements.

---

## 3. Requirement Classification

### 3.1 Priority Levels

| Priority | Meaning |
|---|---|
| P0 | Mandatory functionality required for evaluation |
| P1 | Good-to-have functionality and important engineering verification |
| P2 | Bonus functionality |
| P3 | Optional improvements outside the required evaluation scope |

P0 requirements must be implemented and verified before substantial P2 or P3 development begins.

P1 engineering verification should be implemented alongside the corresponding P0 functionality where practical.

### 3.2 Requirement Identifiers

The following identifiers are used throughout the documentation:

| Prefix | Domain |
|---|---|
| M1 | Authentication and authorization |
| M2 | Order lifecycle and idempotency |
| M3 | Rider location and availability |
| M4 | Asynchronous dispatch and rider assignment |
| M5 | Real-time tracking and ETA |
| M6 | Payment webhook processing |
| M7 | AI support and operational delay classification |
| G1 | Concurrency and race-condition verification |
| G2 | Workload simulator |
| B1 | Multi-order batching |
| B2 | Surge-aware assignment |
| B3 | Rate limiting |
| NFR | Non-functional requirements |
| INV | System invariants |
| EVAL | Evaluation-specific requirements |

These identifiers must be referenced in implementation planning and test traceability.

### 3.3 Requirement Interpretation

Mandatory evaluation requirements originate from the original problem statement.

Where the original statement does not define exact behavior, this document proposes explicit product rules to eliminate ambiguity.

Proposed product rules that materially affect application behavior must be approved before being treated as final implementation requirements.

An unresolved rule must not be silently interpreted by the implementation agent.

---

## 4. Functional Scope

### 4.1 In-Scope Functionality

Acciora includes:

- Customer authentication.
- Restaurant authentication.
- Rider authentication.
- Administrator authentication.
- Role-based authorization.
- Resource ownership enforcement.
- Order creation.
- Order lifecycle management.
- Order cancellation.
- Order creation idempotency.
- Rider location updates.
- Rider availability tracking.
- Rider capacity management.
- Asynchronous dispatch processing.
- Rider offer generation.
- Rider offer expiration.
- Rider offer acceptance.
- Automatic reassignment attempts.
- Payment webhook processing.
- Payment signature verification.
- Payment event idempotency.
- Real-time order status updates.
- Real-time rider location tracking.
- Estimated delivery times.
- AI-assisted customer support.
- Operational delay classification.
- Evaluation actor generation.
- Automated workload simulation.
- Concurrency verification.
- Functional role-specific frontend interfaces.
- OpenAPI documentation.
- Application health monitoring.

### 4.2 Optional Bonus Scope

The following capabilities are classified as bonus functionality:

- Route-compatible multi-order batching.
- Surge-aware rider assignment.
- Rate limiting.

Bonus functionality must not weaken mandatory system guarantees.

### 4.3 Out-of-Scope Functionality

Unless explicitly approved, Acciora does not include:

- Real payment gateway checkout integration.
- Actual financial settlement.
- Refund processing through external financial institutions.
- Restaurant subscription management.
- Rider payroll management.
- Rider incentive settlement.
- Complex restaurant menu management.
- Restaurant inventory management.
- Customer loyalty programs.
- Coupon engines.
- Promotional campaigns.
- Customer reviews and ratings.
- Social networking functionality.
- Multi-city infrastructure management.
- Dedicated native mobile applications.
- Real-time customer-to-rider chat.
- SMS or email notification infrastructure.
- External identity providers.
- Production-grade navigation services.
- Machine learning model training pipelines.
- Independent microservice deployment.
- Kubernetes infrastructure.

Do not implement excluded functionality merely because it is commonly available in commercial food delivery applications.

---

## 5. Actors and Responsibilities

### 5.1 Customer

A customer represents a user placing and tracking food delivery orders.

A customer may:

- Authenticate.
- Create an order.
- View their own orders.
- View their own order details.
- Cancel eligible orders.
- Track their own active deliveries.
- Access their own payment status.
- Ask AI support questions concerning their own orders.

A customer must not:

- Access another customer's orders.
- Change restaurant-controlled order statuses.
- Assign riders.
- Accept rider offers.
- Update rider locations.
- Mark orders as delivered.
- Access unrestricted operational data.
- Manipulate payment confirmation state.

### 5.2 Restaurant

A restaurant represents the entity responsible for accepting and preparing orders.

A restaurant may:

- Authenticate.
- View orders belonging to the restaurant.
- Accept eligible paid orders.
- Mark accepted orders as ready.
- Cancel eligible orders belonging to the restaurant.
- View relevant fulfillment information.

A restaurant must not:

- Modify orders belonging to another restaurant.
- Confirm payments manually.
- Assign riders directly.
- Accept rider offers.
- Mark orders as delivered.
- Access unrelated customer records.
- Modify rider capacity.

### 5.3 Rider

A rider represents a delivery partner.

A rider may:

- Authenticate.
- Submit their current location.
- Manage their own availability.
- View their own valid offers.
- Accept eligible offers addressed to them.
- View their assigned orders.
- Mark eligible assigned orders as picked up.
- Mark eligible assigned orders as delivered.

A rider must not:

- Submit locations for another rider.
- Accept offers addressed to another rider.
- Accept expired offers.
- Accept offers exceeding their capacity.
- Modify unassigned orders.
- Confirm payments.
- Change restaurant preparation states.
- Access unrelated customer orders.

### 5.4 Administrator

An administrator represents an authorized operational user.

An administrator may:

- Authenticate.
- View operational order information.
- View rider availability information.
- View dispatch and assignment information.
- View payment processing status.
- Inspect delayed orders.
- Access operational AI support.
- Inspect delay classifications.
- Access approved administrative functions.

Administrator access does not permit bypassing:

- Order lifecycle restrictions.
- Payment verification.
- Rider capacity restrictions.
- Assignment uniqueness.
- Database integrity constraints.

Administrative overrides are excluded unless explicitly approved.

### 5.5 Payment Provider

The payment provider is an external system actor.

It communicates through the signed payment webhook interface.

It may submit supported payment events.

It must not:

- Authenticate as an ordinary customer.
- Directly change order lifecycle states.
- Bypass signature verification.
- Produce duplicate business effects through repeated events.

### 5.6 Dispatch Worker

The dispatch worker is an internal system actor.

It is responsible for:

- Processing eligible dispatch requests.
- Discovering candidate riders.
- Creating offers.
- Handling expired offers.
- Retrying assignment attempts.
- Recovering interrupted dispatch workflows.

The worker must enforce the same business invariants as externally initiated operations.

### 5.7 AI Support Agent

The AI support agent is an internal application capability.

It may access approved application tools within the authenticated user's authorization scope.

It must not independently modify business state or bypass security restrictions.

### 5.8 Evaluation Client

The evaluation client represents the automated hackathon assessment system.

It interacts with:

- Evaluation actor generation.
- Standard authenticated application APIs.
- Rider offer retrieval.
- Payment webhooks.
- Order retrieval.
- Real-time tracking.

Evaluation requests must exercise actual application behavior.

---

## 6. Role and Permission Matrix

| Operation | Customer | Restaurant | Rider | Admin |
|---|---|---|---|---|
| Create order | Own | No | No | No |
| View order | Own | Associated | Assigned | Operational |
| Accept order | No | Associated | No | No |
| Mark order ready | No | Associated | No | No |
| Mark picked up | No | No | Assigned | No |
| Mark delivered | No | No | Assigned | No |
| Cancel eligible order | Own | Associated | No | No |
| Update rider location | No | No | Own | No |
| Manage rider availability | No | No | Own | No |
| View rider offers | No | No | Own | No |
| Accept rider offer | No | No | Own | No |
| Track order | Own | Associated | Assigned | Operational |
| Ask order-related AI support | Own | Associated | Assigned | Operational |
| View operational analytics | No | No | No | Yes |
| Inspect delayed orders | Own | Associated | Assigned | Operational |
| Generate evaluation actors | Evaluation mechanism only | No | No | No |

The evaluation actor generation endpoint is governed by its dedicated evaluation configuration rather than ordinary role permissions.

All access decisions must be enforced by the backend.

A valid role alone does not establish ownership of a resource.

---

## 7. Core Domain Concepts

### 7.1 User

A user is an authenticated identity associated with an approved application role.

Supported roles:

- CUSTOMER
- RESTAURANT
- RIDER
- ADMIN

Each user must have a unique application identity.

### 7.2 Restaurant

A restaurant is an order preparation and pickup location.

A restaurant must have:

- A unique identifier.
- An associated authorized identity.
- A valid geographical location.
- A display name.
- An operational availability state where applicable.

### 7.3 Customer

A customer is an identity authorized to create and manage their own orders.

Customer delivery information belongs to the corresponding order.

### 7.4 Rider

A rider is a delivery identity with:

- A unique identifier.
- A configured order capacity.
- A current active assignment count.
- A current availability state.
- A last known geographical location.
- A last successful location update timestamp.

### 7.5 Order

An order represents a customer request for restaurant fulfillment and delivery.

An order must include sufficient information to establish:

- Order identity.
- Customer ownership.
- Restaurant ownership.
- Order contents or approved order description.
- Authoritative total amount.
- Payment status.
- Fulfillment status.
- Delivery destination.
- Creation time.
- Relevant lifecycle timestamps.
- Current assignment information where applicable.

Exact request and response fields are defined in `API_CONTRACT.md`.

### 7.6 Payment

A payment represents the verified financial confirmation associated with an order.

Payment confirmation is separate from fulfillment state.

A payment event must not directly bypass the order lifecycle.

### 7.7 Dispatch Request

A dispatch request represents a durable request to initiate or continue rider assignment.

Dispatch requests may be delivered more than once.

Repeated processing must not produce duplicate assignments.

### 7.8 Rider Offer

A rider offer represents a temporary opportunity for a specific rider to accept responsibility for a specific order.

An offer has:

- A unique identifier.
- An associated order.
- An intended rider.
- A creation timestamp.
- An expiration timestamp.
- A lifecycle state.

An offer is not equivalent to a confirmed assignment.

### 7.9 Rider Assignment

A rider assignment represents confirmed responsibility for fulfilling an order.

An assignment becomes active only after successful completion of the authorized offer acceptance workflow.

### 7.10 Tracking Event

A tracking event represents an observable change in an order or its associated delivery state.

Examples include:

- Order status change.
- Payment confirmation.
- Rider assignment.
- Rider location update.
- ETA update.
- Delivery completion.

---

## 8. System-Wide Business Invariants

The following invariants are non-negotiable.

They must remain true under concurrent requests, duplicate events, worker retries, application restarts, and infrastructure failures.

### INV-001 — Unique Active Assignment

An order must have no more than one active rider assignment.

Multiple riders must never simultaneously hold confirmed responsibility for the same order.

### INV-002 — Rider Capacity

A rider's active assignments must never exceed their configured capacity.

Capacity enforcement must remain correct under concurrent acceptance requests.

### INV-003 — Valid Offer Acceptance

An offer may result in an assignment only when:

- The offer exists.
- The authenticated rider owns the offer.
- The offer remains valid.
- The offer has not expired.
- The order remains eligible.
- The order is not already assigned.
- The rider remains eligible.
- The rider has sufficient capacity.

### INV-004 — Valid Order Transitions

An order may transition only according to the approved order lifecycle.

Invalid, skipped, or unauthorized transitions must be rejected.

### INV-005 — Payment Before Restaurant Acceptance

A restaurant must not accept an order unless its required payment has been successfully verified.

A client-provided payment status is not sufficient evidence.

### INV-006 — Idempotent Order Creation

Repeated valid requests using the same applicable idempotency key and equivalent payload must not create multiple orders.

### INV-007 — Idempotent Payment Processing

Repeated delivery of the same payment event must not produce duplicate payment records or repeated business effects.

### INV-008 — Asynchronous Dispatch

Actual rider discovery, offer creation, timeout processing, and assignment retries must execute outside the initiating HTTP request.

### INV-009 — Resource Ownership

Users must not access or modify protected resources belonging to unauthorized actors.

### INV-010 — Authoritative Business State

Durable order, payment, assignment, and capacity state must have an authoritative source.

Cached information must not override durable business invariants.

### INV-011 — Terminal State Protection

Delivered and cancelled orders must not re-enter the active fulfillment lifecycle.

### INV-012 — Capacity Release

An active assignment must release its consumed rider capacity exactly once when the approved assignment termination condition occurs.

### INV-013 — Valid Geographical Data

Invalid geographical coordinates must not be accepted as rider or delivery locations.

### INV-014 — Grounded AI Responses

AI responses must not fabricate application state, payment outcomes, rider locations, delivery estimates, or delay reasons.

### INV-015 — Monetary Integrity

Order totals and payment amounts must not be silently modified by clients or repeated events.

### INV-016 — Evaluation Integrity

Evaluation hooks must not bypass the application's normal business invariants.

---

## 9. M1 — Authentication and Authorization

Priority: P0

Evaluation weight: 10 points.

### M1.1 Authentication

The application must provide an authentication mechanism that issues valid JWT access tokens.

Authenticated requests must establish the identity and role of the caller.

The system must support:

- CUSTOMER
- RESTAURANT
- RIDER
- ADMIN

The authentication mechanism must reject:

- Invalid credentials.
- Invalid tokens.
- Expired tokens.
- Malformed tokens.
- Tokens with invalid signatures.
- Tokens that cannot establish a valid application identity.

### M1.2 Identity Integrity

The application must not trust client-supplied user identities when an authenticated identity is available.

For example:

- A customer cannot create an order on behalf of another customer by changing a request field.
- A rider cannot update another rider's location by changing a path identifier.
- A restaurant cannot modify another restaurant's order by supplying a different restaurant identifier.

### M1.3 Role-Based Authorization

Each protected operation must enforce the required role.

An authenticated user with an incorrect role must be denied access.

Role checks must not depend exclusively on frontend navigation or visibility.

### M1.4 Resource Ownership

Role authorization and resource ownership are separate requirements.

For example:

A valid CUSTOMER token does not authorize access to every customer order.

A valid RIDER token does not authorize acceptance of every available rider offer.

### M1.5 Input Validation

All externally supplied data must be validated.

Validation includes:

- Required fields.
- Supported enum values.
- Valid identifiers.
- String length restrictions.
- Numeric ranges.
- Monetary precision.
- Coordinate ranges.
- Request header requirements.
- Valid request body structure.

Invalid requests must return consistent error responses.

### M1.6 Evaluation Actor Authentication

Actors generated through the evaluation endpoint must receive tokens compatible with the normal authentication mechanism.

Evaluation actors must be subject to ordinary role and ownership restrictions.

### M1.7 Acceptance Criteria

- [ ] Valid users can authenticate.
- [ ] Valid JWT tokens authorize permitted operations.
- [ ] Missing authentication is rejected.
- [ ] Invalid and expired tokens are rejected.
- [ ] Incorrect roles are rejected.
- [ ] Cross-user resource access is rejected.
- [ ] Cross-restaurant order modification is rejected.
- [ ] Cross-rider location updates are rejected.
- [ ] Cross-rider offer acceptance is rejected.
- [ ] Invalid input produces consistent errors.
- [ ] Evaluation actor tokens work with standard application endpoints.

---

## 10. M2 — Order Lifecycle and Idempotency

Priority: P0

Evaluation weight: 15 points.

### M2.1 Order Creation

Required endpoint:

    POST /api/orders

The endpoint must support the required `Idempotency-Key` request header.

Only an authorized customer may create an order.

The order must be associated with the authenticated customer.

Order creation must validate:

- Restaurant identity.
- Required order information.
- Delivery destination.
- Monetary values.
- Restaurant availability where applicable.
- Idempotency key.
- Request payload structure.

The system must assign a unique order identifier.

A successfully created order begins in the PLACED fulfillment state.

Payment status is tracked independently.

### M2.2 Monetary Values

Order totals must use exact decimal monetary semantics.

Floating-point rounding must not introduce financial inconsistencies.

The default proposed currency is INR.

Negative order totals are prohibited.

The authoritative total must be determined or validated by the backend.

If the evaluation contract supplies a total directly, the system must validate it and persist it as the immutable expected payment amount.

Clients must not modify the expected payment amount after order creation.

### M2.3 Fulfillment States

Supported fulfillment states:

- PLACED
- ACCEPTED
- READY
- PICKED_UP
- DELIVERED
- CANCELLED

The primary fulfillment lifecycle is:

    PLACED
       |
       v
    ACCEPTED
       |
       v
      READY
       |
       v
    PICKED_UP
       |
       v
    DELIVERED

CANCELLED is a terminal state reachable only from explicitly permitted non-terminal states.

Payment and dispatch states must not be encoded by adding arbitrary fulfillment statuses.

### M2.4 Order Transition Matrix

The following transition rules are proposed for approval where the original problem statement does not specify exact cancellation or actor behavior.

| Current state | Requested state | Authorized actor | Preconditions |
|---|---|---|---|
| PLACED | ACCEPTED | Associated restaurant | Payment confirmed |
| PLACED | CANCELLED | Owning customer or associated restaurant | Order remains eligible |
| ACCEPTED | READY | Associated restaurant | Order remains active |
| ACCEPTED | CANCELLED | Associated restaurant | Order has not reached READY |
| READY | PICKED_UP | Assigned rider | Active valid assignment |
| READY | CANCELLED | None | Prohibited under proposed policy |
| PICKED_UP | DELIVERED | Assigned rider | Active valid assignment |
| PICKED_UP | CANCELLED | None | Prohibited |
| DELIVERED | Any different state | None | Terminal state |
| CANCELLED | Any different state | None | Terminal state |

Customer cancellation after restaurant acceptance is excluded under the proposed policy.

This cancellation policy must be approved before implementation.

### M2.5 Invalid Transitions

The system must reject:

- PLACED directly to READY.
- PLACED directly to PICKED_UP.
- PLACED directly to DELIVERED.
- ACCEPTED directly to DELIVERED.
- READY directly to DELIVERED.
- DELIVERED back to any active state.
- CANCELLED back to any active state.
- Unauthorized actor transitions.
- Restaurant acceptance before payment confirmation.
- Rider pickup without a valid assignment.
- Rider delivery completion without prior pickup.

Invalid transitions must not partially modify order state.

### M2.6 Repeated Status Requests

Repeated status requests must not duplicate business side effects.

Proposed behavior:

- A repeated request for the already established status returns the current state when the caller remains authorized.
- It does not create duplicate dispatch requests.
- It does not release rider capacity again.
- It does not duplicate payment effects.
- It does not produce misleading additional lifecycle events.

A repeated request must not be treated as successful if authorization or ownership requirements are no longer satisfied.

### M2.7 Cancellation Effects

Successful cancellation must:

- Persist the CANCELLED state.
- Prevent future fulfillment transitions.
- Prevent future rider assignment.
- Invalidate outstanding offers.
- Terminate an existing active assignment when applicable.
- Release consumed rider capacity exactly once.
- Prevent queued dispatch requests from recreating an assignment.
- Publish the appropriate tracking update.

Cancellation must not automatically claim that a financial refund has occurred.

Actual external refund processing is outside the approved project scope.

### M2.8 Order Creation Idempotency

The idempotency mechanism must prevent duplicate order creation.

Proposed key scope:

    Authenticated customer + operation + idempotency key

The same key used by different customers must not incorrectly associate their orders.

For the same applicable key:

- Equivalent request payloads return the original order result.
- Materially different payloads produce a conflict.
- Concurrent equivalent requests produce only one order.
- Concurrent conflicting requests do not produce multiple orders.
- A successful order remains associated with its idempotency record.

Payload equivalence must be determined using the approved request semantics rather than accidental JSON formatting differences.

Idempotency must survive application restarts.

The system must not rely exclusively on process-local memory.

### M2.9 Order Retrieval

Required endpoint:

    GET /api/orders/:id

The response must expose at least the evaluator-required fields:

    {
      "id": "...",
      "status": "...",
      "total": 0
    }

Additional approved fields may be included.

The returned status must reflect authoritative fulfillment state.

The returned total must reflect the authoritative expected payment amount.

Access must follow role and ownership restrictions.

### M2.10 Order Status Updates

Required endpoint:

    POST /api/orders/:id/status

The endpoint must enforce:

- Authentication.
- Role authorization.
- Resource ownership.
- Valid target status.
- Valid transition.
- Required payment state.
- Required assignment state.
- Concurrency-safe state modification.

### M2.11 Acceptance Criteria

- [ ] Customers can create valid orders.
- [ ] New orders begin in PLACED state.
- [ ] Order totals remain financially consistent.
- [ ] Duplicate equivalent requests create only one order.
- [ ] Conflicting idempotency payloads are rejected.
- [ ] Concurrent duplicate requests create only one order.
- [ ] All legal transitions succeed.
- [ ] Illegal transitions are rejected.
- [ ] Unauthorized transitions are rejected.
- [ ] Unpaid orders cannot be accepted.
- [ ] Unassigned riders cannot perform pickup.
- [ ] Terminal orders cannot re-enter fulfillment.
- [ ] Cancellation invalidates outstanding dispatch activity.
- [ ] Repeated terminal requests do not release capacity twice.
- [ ] Order retrieval satisfies the mandatory evaluation contract.

---

## 11. M3 — Rider Location and Availability

Priority: P0

Evaluation weight: 10 points.

### M3.1 Rider Location Updates

Required endpoint:

    POST /api/riders/:id/location

An authenticated rider may submit location updates for their own identity.

The application must support location updates approximately every five seconds per active rider.

Each accepted location update must establish:

- Rider identity.
- Latitude.
- Longitude.
- Last successful update time.

The authoritative server receipt time must be available for freshness evaluation.

Client-provided timestamps must not independently override server-side freshness checks.

### M3.2 Coordinate Validation

Valid geographical coordinate ranges:

- Latitude: -90 through +90 inclusive.
- Longitude: -180 through +180 inclusive.

The application must reject:

- Missing coordinates.
- Non-numeric coordinates.
- NaN values.
- Infinite values.
- Coordinates outside the permitted ranges.
- Unauthorized location submissions.

The geographical origin (0, 0) is a valid coordinate and must not be rejected solely because its values are zero.

### M3.3 Location Freshness

A rider must be considered offline when no successful location update has been received for 60 seconds.

Proposed exact boundary:

    Online: location age < 60 seconds
    Offline: location age >= 60 seconds

An offline rider must not be selected for new dispatch offers.

An offline rider must not accept a new offer unless eligibility has been restored through a valid fresh location update.

### M3.4 Rider Availability

Location freshness and explicit availability are separate concepts.

A rider may have a fresh location while being unavailable for new orders.

A rider is eligible for new assignment only when all applicable conditions hold:

- Rider identity is valid.
- Rider is operationally enabled.
- Rider is available for new work.
- Rider location is fresh.
- Rider location satisfies the configured dispatch radius.
- Rider has sufficient capacity.
- Rider is not otherwise excluded by the active dispatch workflow.

### M3.5 Rider Capacity

Each rider must have a positive configured capacity.

The evaluation actor endpoint must support its required `rider_capacity` parameter.

The standard proposed rider capacity is two concurrent active assignments.

Capacity is not the same as the number of offers received.

Confirmed active assignments consume rider capacity.

Outstanding offers must be managed so they cannot cause capacity violations when accepted concurrently.

### M3.6 Capacity Calculation

Conceptually:

    Available capacity =
        Configured capacity - Active assignment count

Available capacity must never become negative.

Capacity must be evaluated using authoritative assignment state.

A stale cached capacity value must not permit an invalid assignment.

### M3.7 Offline Riders with Existing Assignments

A rider becoming offline must not automatically erase or duplicate an existing assignment.

The system must:

- Preserve existing assignment integrity.
- Mark tracking location as stale.
- Exclude the rider from new dispatch activity.
- Expose the offline condition to authorized operational monitoring.
- Restore fresh tracking when valid location updates resume.

Automatic reassignment of already picked-up orders is outside the approved scope.

### M3.8 Location Ordering

The system must prevent older location information from replacing newer authoritative location information when update ordering can be established reliably.

Duplicate updates must not corrupt rider availability.

The precise location sequencing contract is defined in `API_CONTRACT.md`.

### M3.9 Location Privacy

Rider location information must only be exposed to:

- The rider.
- Authorized users associated with the active delivery.
- Authorized operational users.
- Internal services requiring it for dispatch.

Customers must not receive unrestricted access to every rider's location.

### M3.10 Acceptance Criteria

- [ ] Riders can update their own locations.
- [ ] Unauthorized rider location updates are rejected.
- [ ] Invalid coordinates are rejected.
- [ ] Location freshness is maintained correctly.
- [ ] Riders become offline at the defined threshold.
- [ ] Offline riders are excluded from new assignment.
- [ ] Fresh updates restore online eligibility.
- [ ] Rider capacity is configurable.
- [ ] Capacity calculations remain consistent.
- [ ] Existing assignments survive rider offline transitions.
- [ ] Stale tracking information is identified.
- [ ] Frequent location updates do not corrupt durable business state.

---

## 12. M4 — Asynchronous Dispatch and Rider Assignment

Priority: P0

Evaluation weight: 20 points.

This is the highest-weighted individual mandatory requirement.

### M4.1 Asynchronous Dispatch Requirement

Dispatch processing must use an asynchronous worker and queue.

Actual dispatch processing must never occur inside the order creation HTTP request.

The initiating request may persist business state and record the required dispatch intent.

It must not synchronously:

- Search candidate riders.
- Execute the complete assignment algorithm.
- Wait for rider acceptance.
- Wait for offer expiration.
- Perform reassignment attempts.

HTTP requests must not remain blocked while dispatch workflows execute.

### M4.2 Dispatch Eligibility

The proposed dispatch trigger is successful restaurant acceptance of a paid order.

This permits rider assignment while the restaurant prepares the order.

An order is eligible for dispatch when:

- Its payment is confirmed.
- Its fulfillment state is ACCEPTED or READY.
- It is not cancelled.
- It is not delivered.
- It does not already have an active assignment.
- It is not otherwise excluded by an approved business condition.

An unpaid PLACED order must not consume rider assignment capacity.

The exact dispatch trigger must be approved before implementation.

### M4.3 Candidate Discovery

The dispatch worker must identify eligible riders near the restaurant pickup location.

Candidate selection must consider:

- Geographical distance from the pickup location.
- Location freshness.
- Rider availability.
- Rider capacity.
- Existing assignment restrictions.
- Current offer eligibility.

The mandatory baseline assignment strategy is nearest eligible rider selection.

The baseline search must not select a farther rider when a nearer eligible rider is available unless an approved rule justifies the difference.

### M4.4 Dispatch Radius

The dispatch radius must be configurable.

Proposed initial radius:

    5 kilometers from the restaurant pickup location.

A rider outside the configured radius must not receive an offer under the baseline strategy.

The initial radius and any radius expansion behavior require approval.

Do not introduce unlimited geographical searches.

### M4.5 Deterministic Candidate Ordering

When multiple riders are equally suitable under the baseline strategy, the system should apply a stable tie-breaking rule.

The same candidate information should produce consistent ordering.

The technical ordering mechanism is defined in `ARCHITECTURE.md`.

### M4.6 Rider Offer Creation

An offer must be associated with:

- Exactly one order.
- Exactly one intended rider.
- A unique offer identifier.
- An authoritative creation time.
- An authoritative expiration time.

The proposed baseline dispatch policy permits at most one currently actionable offer per order.

Sequential offers reduce unnecessary competing rider notifications.

Regardless of offer count, only one active assignment may ever exist for an order.

### M4.7 Offer Expiration

Every rider offer expires after 30 seconds.

Proposed exact acceptance boundary:

    Valid: current time < expiration time
    Expired: current time >= expiration time

Offer expiration must be enforced during acceptance even when background timeout processing has not yet executed.

An expired offer must never become valid merely because its stored status has not yet been updated.

### M4.8 Offer Lifecycle

Proposed offer states:

- PENDING
- ACCEPTED
- EXPIRED
- REJECTED
- INVALIDATED

Allowed transitions:

| Current state | Target state | Condition |
|---|---|---|
| PENDING | ACCEPTED | Valid authorized acceptance |
| PENDING | EXPIRED | Offer expiration reached |
| PENDING | REJECTED | Approved explicit rejection |
| PENDING | INVALIDATED | Order or rider no longer eligible |

Terminal offer states must not return to PENDING.

An explicit rider rejection endpoint is optional unless approved as part of the frontend workflow.

### M4.9 Offer Retrieval

Required evaluation endpoint:

    GET /api/riders/:id/offers

The response must include:

    {
      "offers": [
        {
          "offer_id": "...",
          "order_id": "..."
        }
      ]
    }

Only offers belonging to the authenticated rider may be returned.

The endpoint must not expose offers that are already expired or otherwise no longer actionable.

An eligible rider without actionable offers receives an empty offers collection.

### M4.10 Offer Acceptance

Required endpoint:

    POST /api/riders/:id/offers/:offerId/accept

Acceptance must verify all relevant conditions at the time of the operation.

The operation must reject acceptance when:

- The offer does not exist.
- The authenticated rider does not own the offer.
- The offer has expired.
- The offer was rejected.
- The offer was invalidated.
- The order is cancelled.
- The order is delivered.
- The order already has another active assignment.
- The rider is offline.
- The rider is unavailable.
- The rider has reached capacity.
- Another concurrent operation invalidated the offer.

A successful acceptance must establish a valid assignment and consume rider capacity exactly once.

### M4.11 Concurrent Acceptance

The system must remain correct when:

- The same rider submits multiple acceptance requests.
- Multiple riders attempt to accept offers for the same order.
- One rider accepts offers for multiple orders simultaneously.
- Offer expiration occurs during acceptance.
- Order cancellation occurs during acceptance.
- Rider capacity changes during acceptance.
- Duplicate dispatch events execute concurrently.

At most one valid active assignment may result for an order.

Rider capacity must never be exceeded.

### M4.12 Repeated Acceptance

Proposed behavior:

If the same rider repeats a previously successful acceptance request for the same offer, the system may return the existing successful assignment result when it remains appropriate and authorized.

It must not:

- Create another assignment.
- Consume additional capacity.
- Reopen a completed assignment.
- Reactivate a cancelled order.

The exact replay response is defined in `API_CONTRACT.md`.

### M4.13 Offer Timeout and Reassignment

When an offer expires without acceptance, the system must:

1. Recognize the expired offer.
2. Prevent future acceptance of that offer.
3. Determine whether the order remains eligible.
4. Discover the next eligible rider.
5. Create a new offer when possible.
6. Continue the approved dispatch workflow.

The same expired offer must not be repeatedly reactivated.

A rider who ignored or rejected an offer should not immediately receive another offer for the same order while other eligible candidates remain.

### M4.14 No Eligible Riders

If no eligible rider exists:

- The order must remain in its valid fulfillment state.
- The order must remain unassigned.
- The dispatch condition must be observable.
- The system must not create a fake assignment.
- The system must retry according to the approved retry policy.
- The system must stop retrying when the order becomes terminal or otherwise ineligible.

Retry timing and limits are defined in the architecture specification.

The absence of an eligible rider must not automatically cancel a paid order.

### M4.15 Duplicate Dispatch Requests

Repeated processing of the same dispatch request must not:

- Create multiple active assignments.
- Produce duplicate actionable offers for the same dispatch attempt.
- Consume rider capacity multiple times.
- Reopen a terminal order.
- Restart a completed dispatch workflow unnecessarily.

The system must assume duplicate message delivery is possible.

### M4.16 Worker Failure and Recovery

An interrupted worker must not permanently lose an eligible dispatch request.

The system must support recovery after:

- Worker interruption.
- Application restart.
- Temporary database failure.
- Temporary Redis failure.
- Duplicate event delivery.
- Interrupted offer creation.
- Interrupted timeout processing.

Recovered processing must preserve all assignment and capacity invariants.

### M4.17 Assignment Completion

A rider assignment must remain active until an approved termination condition occurs.

Approved termination conditions include:

- Successful delivery.
- Eligible order cancellation before pickup.

Assignment termination must release capacity exactly once.

An assignment must not disappear merely because a rider's location becomes stale.

### M4.18 Assignment Visibility

Authorized users must be able to determine whether an order is:

- Awaiting dispatch eligibility.
- Waiting for an eligible rider.
- Awaiting offer acceptance.
- Assigned.
- Completed.
- Cancelled.

These dispatch conditions must not be confused with fulfillment status.

### M4.19 Acceptance Criteria

- [ ] Dispatch processing runs asynchronously.
- [ ] HTTP order requests do not wait for rider assignment.
- [ ] Only eligible orders enter active dispatch.
- [ ] Nearest eligible riders are prioritized.
- [ ] Offline riders are excluded.
- [ ] Out-of-radius riders are excluded.
- [ ] Unavailable riders are excluded.
- [ ] Capacity-exhausted riders are excluded.
- [ ] Offers expire after 30 seconds.
- [ ] Expired offers cannot be accepted.
- [ ] Offer timeout triggers another eligible candidate.
- [ ] Cross-rider offer acceptance is rejected.
- [ ] Concurrent acceptance cannot create double assignment.
- [ ] Concurrent acceptance cannot exceed rider capacity.
- [ ] Duplicate dispatch requests remain safe.
- [ ] Cancelled orders cannot be reassigned.
- [ ] Completed orders cannot be reassigned.
- [ ] Worker interruption does not permanently lose dispatch work.
- [ ] No-rider conditions are handled without fabricated assignments.
- [ ] Assignment completion releases capacity exactly once.

---

## 13. M5 — Real-Time Tracking and ETA

Priority: P0

Evaluation weight: 15 points.

### M5.1 Real-Time Tracking Interface

Required endpoint:

    GET /api/orders/:id/track

Acciora will use Server-Sent Events as the primary real-time tracking protocol.

The endpoint must provide live delivery information without requiring continuous client polling as the primary tracking mechanism.

### M5.2 Tracking Authorization

Only authorized actors may subscribe to an order's tracking stream.

Authorization must consider:

- Authentication.
- Role.
- Order ownership.
- Restaurant association.
- Rider assignment.
- Operational administrator permissions.

An unauthorized subscription must not expose any tracking information.

### M5.3 Initial Tracking Snapshot

A newly connected authorized client must receive sufficient current information to render the order's existing state.

The initial snapshot should include:

- Order identifier.
- Current fulfillment status.
- Payment status where authorized.
- Current assignment state.
- Rider information where available.
- Latest permitted rider location.
- Location freshness.
- Current ETA where available.

The exact event payload is defined in `API_CONTRACT.md`.

### M5.4 Live Status Updates

Connected authorized clients must receive relevant updates when:

- Payment is confirmed.
- Restaurant accepts the order.
- Order becomes ready.
- Rider assignment succeeds.
- Order is picked up.
- Order is delivered.
- Order is cancelled.
- Relevant rider availability changes.

Internal worker events that have no user-facing significance need not be exposed.

### M5.5 Live Rider Location

When an order has an active assignment, authorized tracking clients must receive relevant rider location updates.

Location information must:

- Correspond to the assigned rider.
- Reflect the latest valid available location.
- Include sufficient freshness information.
- Avoid exposing unrelated riders.
- Stop representing an unrelated or completed assignment as active.

### M5.6 Location Freshness in Tracking

When a rider becomes offline:

- The last known location may remain visible.
- The location must be identified as stale.
- The application must not imply continuous live movement.
- ETA confidence must reflect unavailable fresh information.

The system must not fabricate intermediate rider movement.

### M5.7 ETA Requirements

ETA represents an estimate rather than a guaranteed delivery time.

ETA must be derived from available application information.

Relevant information includes:

- Rider location.
- Restaurant pickup location.
- Customer delivery location.
- Order fulfillment stage.
- Restaurant preparation state.
- Approved travel speed assumptions.
- Approved route-distance approximation.

Before pickup, ETA should account for the remaining pickup and delivery journey.

After pickup, ETA should account for the remaining delivery journey.

### M5.8 ETA Without Rider Assignment

If an order does not yet have an assigned rider, the application must not fabricate a rider-based ETA.

The system may return:

- An unavailable ETA.
- A clearly identified provisional estimate based on approved assumptions.

The chosen behavior must be consistent with the approved API contract.

### M5.9 ETA With Stale Location

If the rider location becomes stale:

- The system must not present the previous ETA as newly calculated from fresh location data.
- The previous estimate may be retained with an explicit stale indicator.
- Alternatively, ETA may be marked unavailable.

### M5.10 ETA Terminal Behavior

For delivered orders:

- Remaining delivery time is zero or represented as completed according to the API contract.

For cancelled orders:

- Active delivery ETA is unavailable.

ETA must never be negative.

### M5.11 Reconnection

Clients must be able to recover from interrupted tracking connections.

After reconnection, the client must receive authoritative current state.

The application must not require a client to have received every previous event in order to render a correct current order status.

### M5.12 Tracking Event Consistency

The tracking stream must not expose uncommitted or rolled-back business changes as successful state transitions.

Repeated event delivery must not create incorrect frontend state.

Older events must not regress a newer authoritative order state.

### M5.13 Terminal Tracking Behavior

After an order becomes delivered or cancelled:

- The terminal status must remain observable.
- Active rider movement must no longer be presented as part of that completed delivery.
- Unnecessary tracking resources must be released according to the approved connection lifecycle.

### M5.14 Acceptance Criteria

- [ ] Authorized users can establish tracking connections.
- [ ] Unauthorized users cannot subscribe.
- [ ] New connections receive current order state.
- [ ] Order status changes appear in real time.
- [ ] Rider assignment changes appear in real time.
- [ ] Assigned rider locations appear in real time.
- [ ] Stale locations are identified.
- [ ] ETA reflects the current fulfillment stage.
- [ ] ETA is not fabricated when required data is unavailable.
- [ ] ETA never becomes negative.
- [ ] Reconnection restores authoritative state.
- [ ] Duplicate events do not regress client state.
- [ ] Cancelled and delivered orders terminate active tracking behavior appropriately.

---

## 14. M6 — Payment Webhook Processing

Priority: P0

Evaluation weight: 10 points.

### M6.1 Payment Model

Acciora uses externally confirmed payment events.

The system does not require integration with a real payment gateway checkout interface.

The mandatory payment workflow must be exercised through the signed webhook endpoint.

### M6.2 Payment Status

Proposed payment states:

- PENDING
- SUCCEEDED

Additional payment states may be introduced only when required by approved functionality.

A newly created order begins with payment pending.

A verified successful payment event changes payment state to SUCCEEDED.

Payment state remains separate from order fulfillment state.

### M6.3 Required Webhook Endpoint

    POST /api/payments/webhook

Required event body:

    {
      "id": "event_identifier",
      "type": "payment.succeeded",
      "data": {
        "order_id": "order_identifier",
        "amount": 100.00
      }
    }

The exact field names must remain compatible with the original evaluation contract.

### M6.4 Required Signature Header

    X-Signature: t=<unix_seconds>,v1=<hex_signature>

The expected signature is:

    HMAC-SHA256(secret, "<t>.<raw body>")

Where:

- `secret` is the configured webhook signing secret.
- `t` is the timestamp supplied in the signature header.
- `raw body` is the original unmodified request body.
- The signature is represented as hexadecimal text.

The required evaluator deployment secret is:

    whsec_aiopen_r2_test

This value is prescribed evaluation configuration.

It must be supplied through the approved environment configuration and must not become a hardcoded general-purpose application secret.

### M6.5 Signature Validation

The application must reject requests with:

- Missing signature headers.
- Malformed signature headers.
- Missing timestamps.
- Invalid timestamps.
- Missing signature values.
- Invalid hexadecimal signatures.
- Incorrect HMAC signatures.
- Modified request bodies.
- Invalid signing secrets.

Signature verification must use the original raw request body.

Parsing and reserializing the JSON body must not replace the signed bytes.

### M6.6 Timestamp Freshness

The webhook timestamp must be validated to reduce replay exposure.

Proposed default tolerance:

    300 seconds.

Requests outside the approved timestamp tolerance must be rejected.

The tolerance must be configurable where appropriate.

The exact boundary and treatment of future timestamps must be defined in `API_CONTRACT.md`.

This tolerance is a proposed engineering decision rather than an explicit original evaluation requirement.

### M6.7 Supported Event Type

Mandatory supported event type:

    payment.succeeded

Unsupported event types must not produce payment confirmation.

The exact acknowledgment behavior for unsupported event types is defined in the API contract.

### M6.8 Payment Amount Validation

The received payment amount must match the order's authoritative expected payment amount.

The system must reject or safely record mismatched amounts without confirming the order as paid.

Validation must protect against:

- Negative amounts.
- Invalid numeric values.
- Incorrect precision.
- Underpayment.
- Overpayment.
- Currency mismatch where currency is supplied.
- Payment events referencing nonexistent orders.

### M6.9 Payment Event Idempotency

Each external payment event identifier must be processed idempotently.

Repeated delivery of the same valid event must not:

- Create duplicate successful payment records.
- Confirm the same payment multiple times.
- Produce repeated business effects.
- Change the order total.
- Trigger duplicate downstream workflows.

The system must remain safe when identical events arrive concurrently.

### M6.10 Conflicting Event Identifiers

If the same external event identifier is reused with materially different event information, the system must not silently overwrite the original processed event.

The conflict must be rejected or recorded according to the approved API behavior.

### M6.11 Multiple Successful Events for One Order

Different external event identifiers may reference the same order.

The system must not create multiple successful payment confirmations for one order.

A subsequent valid success event for an already paid order must not duplicate financial or fulfillment effects.

Unexpected duplicate payment information should remain observable for operational investigation.

### M6.12 Payment and Order Acceptance

A successful payment webhook must not automatically skip the restaurant acceptance step.

The order remains in its current valid fulfillment state.

The restaurant may subsequently accept the order when all required conditions are satisfied.

### M6.13 Payment and Cancellation

A payment event may arrive concurrently with order cancellation.

The system must preserve a truthful record of valid external payment information without reopening a cancelled order.

A late payment confirmation must not:

- Reactivate a cancelled order.
- Trigger rider dispatch.
- Create an active assignment.
- Claim that a refund has occurred.

The exact operational handling of a valid late payment requires approval.

### M6.14 Failure Recovery

If payment processing fails before durable completion, retrying the event must remain safe.

The system must not mark an event successfully processed when its required payment state changes were not durably completed.

### M6.15 Acceptance Criteria

- [ ] Valid signed payment events are accepted.
- [ ] Invalid signatures are rejected.
- [ ] Missing signature headers are rejected.
- [ ] Modified request bodies are rejected.
- [ ] Invalid timestamps are rejected.
- [ ] Unsupported event types cannot confirm payments.
- [ ] Unknown orders cannot become paid.
- [ ] Incorrect payment amounts cannot confirm payments.
- [ ] Duplicate events produce one business effect.
- [ ] Concurrent duplicate events remain safe.
- [ ] Conflicting event identifiers are handled safely.
- [ ] Multiple success events do not duplicate payment confirmation.
- [ ] Restaurant acceptance requires verified payment.
- [ ] Payment confirmation does not skip fulfillment states.
- [ ] Late payment cannot reactivate a cancelled order.
- [ ] The exact mandatory webhook contract remains compatible.

---

## 15. M7 — AI Support and Delay Classification

Priority: P0

Evaluation weight: 10 points.

### M7.1 AI Support Objective

Acciora must provide genuine AI-assisted support grounded in actual application data.

The AI capability must help authorized users understand:

- Current order status.
- Current delivery progress.
- Rider assignment state.
- Estimated delivery time.
- Reasons for delivery delays.
- Relevant next steps.

The application must not implement a static chatbot and present it as genuine AI integration.

### M7.2 Required Endpoint

    POST /api/support/ask

The endpoint must accept an authorized support question and return a grounded response.

The exact request and response structures are maintained in `API_CONTRACT.md`.

### M7.3 Mandatory Question Categories

The AI support system must handle questions equivalent to:

    Where is my order?

    Why is my order late?

    Has my order been accepted?

    Has a rider been assigned?

    Has my food been picked up?

    What is the estimated delivery time?

    Why has my delivery not started?

Questions may be expressed using natural language rather than exact predefined strings.

### M7.4 Genuine Tool Calling

The AI model must use approved application tools to retrieve relevant operational information.

Potential tool capabilities include:

- Retrieve authorized order information.
- Retrieve current payment status.
- Retrieve current dispatch status.
- Retrieve rider assignment information.
- Retrieve permitted rider location.
- Retrieve current ETA.
- Retrieve deterministic delay classification.
- Retrieve relevant lifecycle timestamps.

The exact tool interfaces are defined in `ARCHITECTURE.md`.

The model must not receive unrestricted access to the database.

### M7.5 Grounding Requirements

AI responses must distinguish:

- Verified application facts.
- Estimated information.
- Unknown information.
- Possible explanations.
- Confirmed delay classifications.

The AI model must not invent a reason merely because the user asks why an order is delayed.

For example:

If no rider has been assigned, the response may explain that the order is awaiting rider assignment.

It must not claim that traffic congestion caused the delay without supporting information.

### M7.6 Authorization

AI support must operate within the authenticated user's permissions.

A customer may ask about their own orders.

A restaurant may ask about associated orders.

A rider may ask about assigned orders.

An administrator may access approved operational information.

The AI model must not bypass authorization by accepting a different user identifier in natural-language input.

Every tool invocation must enforce the relevant authorization requirements.

### M7.7 Proposed Delay Classification Categories

Delay classification should be deterministic and derived from application state.

Proposed categories:

| Classification | Meaning |
|---|---|
| PAYMENT_PENDING | Required payment has not been confirmed |
| RESTAURANT_ACCEPTANCE_DELAY | Restaurant acceptance exceeds the approved threshold |
| PREPARATION_DELAY | Restaurant preparation exceeds the approved threshold |
| RIDER_UNAVAILABLE | No eligible rider is currently available |
| ASSIGNMENT_DELAY | Rider assignment exceeds the approved threshold |
| PICKUP_DELAY | Assigned rider has not picked up within the approved threshold |
| RIDER_OFFLINE | Assigned rider location is stale |
| DELIVERY_DELAY | Delivery exceeds the applicable expected duration |
| NO_DELAY | Available information does not indicate a delay |
| INSUFFICIENT_DATA | Available information is insufficient for classification |

These categories are proposed application-level classifications.

The original problem statement requires delay classification but does not establish these exact enum values.

### M7.8 Delay Thresholds

The application must use configurable and documented thresholds for delay classification.

Proposed initial values:

| Condition | Proposed threshold |
|---|---|
| Restaurant acceptance delay | 5 minutes after verified payment |
| Preparation delay | 20 minutes after restaurant acceptance |
| Assignment delay | 2 minutes after dispatch eligibility |
| Pickup delay | 10 minutes after both order readiness and rider assignment |
| Rider offline | 60 seconds since last valid location update |
| Delivery delay | More than 5 minutes beyond the applicable expected delivery time |

These thresholds require approval.

They are demonstration defaults, not empirically validated service-level commitments.

### M7.9 Multiple Delay Conditions

An order may satisfy multiple delay conditions simultaneously.

The classification system should preserve relevant supporting conditions.

When a primary classification is required, use a documented deterministic priority rule.

The AI model must not independently choose an unsupported primary cause.

### M7.10 Operational Delay Visibility

Authorized administrators must be able to inspect delayed orders and their classifications.

Operational information should include:

- Order identifier.
- Current fulfillment state.
- Current dispatch state.
- Current payment state.
- Relevant timestamps.
- Primary delay classification.
- Supporting conditions.
- Available ETA information.

Operational visibility must use actual application data.

### M7.11 Prompt Injection Protection

User-provided text must not override:

- Application security.
- Authorization.
- Resource ownership.
- Tool restrictions.
- System-level AI instructions.
- Data access boundaries.

Requests attempting to access unauthorized orders must be rejected or answered without exposing protected information.

### M7.12 AI Failure Behavior

If the AI provider is unavailable:

- The application must handle the failure gracefully.
- It must not fabricate a successful AI response.
- It may provide an explicitly identified deterministic fallback based on verified application information.
- It must not expose provider credentials or internal exception details.

### M7.13 AI Read-Only Scope

The AI support capability must remain read-only.

The AI model must not independently:

- Cancel orders.
- Confirm payments.
- Assign riders.
- Accept offers.
- Change order statuses.
- Modify rider capacity.
- Change application configuration.
- Execute arbitrary database operations.

### M7.14 Acceptance Criteria

- [ ] The support endpoint accepts natural-language questions.
- [ ] A genuine AI provider is integrated.
- [ ] The model uses approved application tools.
- [ ] Order status responses reflect actual application data.
- [ ] Delay explanations use verified information.
- [ ] ETA responses distinguish estimates from guarantees.
- [ ] Unauthorized order access is prevented.
- [ ] Prompt injection cannot bypass authorization.
- [ ] Missing information is acknowledged.
- [ ] Delay classification is deterministic.
- [ ] Operational users can inspect delayed orders.
- [ ] Provider failures are handled gracefully.
- [ ] AI support cannot modify business state.
- [ ] Live provider integration is verified separately from mocked tests.

---

## 16. G1 — Dispatch Concurrency Verification

Priority: P1

G1 establishes explicit verification of the critical dispatch invariants.

### G1.1 Required Race Scenarios

The application must be tested against concurrent scenarios involving:

- Multiple riders competing for the same order.
- One rider accepting multiple orders.
- Duplicate acceptance requests.
- Offer expiration racing with acceptance.
- Order cancellation racing with acceptance.
- Duplicate dispatch worker processing.
- Concurrent capacity release.
- Concurrent capacity consumption.
- Duplicate payment events.
- Duplicate order creation requests.

### G1.2 Verification Requirements

Tests must establish that:

- No order receives multiple active assignments.
- No rider exceeds configured capacity.
- Expired offers cannot become accepted.
- Terminal orders cannot receive assignments.
- Capacity is released exactly once.
- Durable business state remains internally consistent.

### G1.3 Real Infrastructure

Critical concurrency guarantees must be verified using the approved real database and supporting infrastructure.

Mock-only tests are insufficient evidence for database-level race-condition safety.

### G1.4 Acceptance Criteria

- [ ] Actual overlapping operations are tested.
- [ ] Database state is inspected after concurrent execution.
- [ ] No duplicate active assignments are observed.
- [ ] No capacity violations are observed.
- [ ] Expiration boundaries are verified.
- [ ] Cancellation races are verified.
- [ ] Repeated event processing is verified.
- [ ] Tests are repeatable and automated.

Detailed test scenarios belong to `TESTING.md`.

---

## 17. G2 — Workload Simulator

Priority: P1

### G2.1 Simulator Objective

Provide a reproducible workload simulator that exercises the application's actual APIs and asynchronous workflows.

The simulator must demonstrate realistic interaction among customers, restaurants, riders, and payment events.

### G2.2 Minimum Required Scenario

The simulator must support at least:

- 200 orders.
- 100 riders.

The workload must exercise meaningful concurrent application behavior.

### G2.3 Simulation Capabilities

The simulator should support:

- Actor creation.
- Rider location updates.
- Concurrent order creation.
- Signed payment events.
- Restaurant acceptance.
- Restaurant readiness.
- Rider offer polling.
- Rider offer acceptance.
- Order pickup.
- Order delivery.
- Offer expiration scenarios.
- Rider offline scenarios.
- Configurable rider capacity.
- Configurable request concurrency.
- Configurable workload duration.

### G2.4 Simulator Integrity

The simulator must use actual application interfaces.

It must not:

- Insert completed assignments directly into the database.
- Bypass normal order state transitions.
- Bypass payment signature verification.
- Bypass rider capacity enforcement.
- Artificially mark failed operations as successful.

### G2.5 Simulator Reporting

The simulator must report observable results, including:

- Orders requested.
- Orders successfully created.
- Payment confirmations.
- Dispatch attempts.
- Offers created.
- Offers accepted.
- Offers expired.
- Orders assigned.
- Orders delivered.
- Orders cancelled.
- Failed requests.
- Unexpected errors.
- Duplicate active assignments.
- Rider capacity violations.
- Relevant execution duration and latency metrics.

### G2.6 Acceptance Criteria

- [ ] Simulator can create the required workload.
- [ ] At least 200 orders and 100 riders are supported.
- [ ] Rider location updates occur during simulation.
- [ ] Real payment and dispatch interfaces are exercised.
- [ ] Concurrent assignment behavior is exercised.
- [ ] Simulator results are measurable.
- [ ] No double assignments are observed.
- [ ] No rider capacity violations are observed.
- [ ] Simulation can be reproduced using documented commands.

---

## 18. B1 — Multi-Order Batching

Priority: P2

### B1.1 Objective

Allow a rider to fulfill two compatible orders as part of a coordinated delivery route.

Rider capacity of two alone does not constitute route-aware batching.

### B1.2 Eligibility

Batching may be considered when:

- The rider has sufficient available capacity.
- Both orders remain eligible.
- Pickup locations are compatible.
- Delivery destinations are compatible.
- The combined route does not introduce unacceptable delay.
- Existing assignments remain valid.

### B1.3 Constraints

Batching must not:

- Exceed rider capacity.
- Create duplicate assignments.
- Assign unpaid orders.
- Violate order lifecycle rules.
- Invalidate existing customer commitments without an approved rule.
- Assign incompatible orders merely to maximize rider utilization.

### B1.4 Route Compatibility

The batching decision should consider:

- Pickup proximity.
- Delivery direction.
- Additional travel distance.
- Additional estimated delivery time.
- Existing rider workload.

Exact thresholds and route compatibility calculations must be approved before implementation.

### B1.5 Acceptance Criteria

- [ ] Compatible orders can share a rider route.
- [ ] Incompatible orders are not batched.
- [ ] Capacity restrictions remain enforced.
- [ ] Individual order tracking remains correct.
- [ ] Cancellation of one order does not corrupt the other assignment.
- [ ] Batching does not weaken mandatory dispatch behavior.

---

## 19. B2 — Surge-Aware Assignment

Priority: P2

### B2.1 Objective

Improve rider assignment decisions when local order demand exceeds available rider supply.

### B2.2 Relevant Signals

Potential surge signals include:

- Pending eligible orders.
- Available rider count.
- Available rider capacity.
- Local dispatch backlog.
- Assignment waiting time.
- Geographical demand concentration.

### B2.3 Constraints

Surge-aware assignment must not:

- Violate capacity.
- Assign offline riders.
- Assign out-of-radius riders without an approved rule.
- Bypass payment verification.
- Create multiple active assignments.
- Introduce unsupported pricing changes.

Surge-aware assignment does not automatically imply surge pricing.

### B2.4 Acceptance Criteria

- [ ] The system can identify elevated demand conditions.
- [ ] Assignment behavior responds to approved demand signals.
- [ ] Decisions remain observable and explainable.
- [ ] Baseline dispatch invariants remain intact.
- [ ] Benefits are demonstrated through measurable simulation results.

---

## 20. B3 — Rate Limiting

Priority: P2

### B3.1 Objective

Protect application resources from excessive or abusive request patterns.

### B3.2 Candidate Protected Interfaces

Rate limiting may apply to:

- Authentication.
- Order creation.
- Rider location updates.
- Offer retrieval.
- Offer acceptance.
- AI support.
- Evaluation actor generation.
- Other resource-intensive endpoints.

### B3.3 Constraints

Rate limiting must not interfere with the mandatory expected workload.

In particular:

- Valid rider updates every five seconds must remain supported.
- The evaluation workload must remain executable.
- Concurrent legitimate order creation must remain supported.
- Payment webhook retries must remain safely processable.
- AI support limits must not expose provider credentials.

### B3.4 Behavior

Requests exceeding an approved limit must receive a consistent rate-limit response.

Limits should be configurable by operation and identity where appropriate.

Exact limits are defined in the approved engineering and API specifications.

### B3.5 Acceptance Criteria

- [ ] Excessive requests are limited.
- [ ] Normal application usage remains functional.
- [ ] Expected evaluation traffic remains supported.
- [ ] Rate limiting does not bypass business validation.
- [ ] Limits are configurable and testable.

---

## 21. Mandatory Evaluation Contracts

The following interfaces originate from the original evaluation requirements.

Their exact paths, methods, required fields, and expected behavior must remain compatible.

### EVAL-001 — Order Creation

    POST /api/orders

Required request header:

    Idempotency-Key

### EVAL-002 — Order Status Update

    POST /api/orders/:id/status

### EVAL-003 — Rider Location Update

    POST /api/riders/:id/location

### EVAL-004 — Rider Offer Acceptance

    POST /api/riders/:id/offers/:offerId/accept

### EVAL-005 — Order Retrieval

    GET /api/orders/:id

Required response fields:

    {
      "id": "...",
      "status": "...",
      "total": 100.00
    }

### EVAL-006 — Real-Time Tracking

    GET /api/orders/:id/track

Acciora will implement SSE.

### EVAL-007 — Evaluation Actor Generation

    POST /api/eval/actors

Required request structure:

    {
      "riders": 100,
      "restaurants": 10,
      "customers": 100,
      "near": {
        "lat": 21.1458,
        "lng": 79.0882
      },
      "rider_capacity": 2
    }

Required response structure:

    {
      "riders": [
        {
          "id": "...",
          "token": "...",
          "capacity": 2
        }
      ],
      "restaurants": [
        {
          "id": "...",
          "token": "..."
        }
      ],
      "customers": [
        {
          "id": "...",
          "token": "..."
        }
      ]
    }

The numerical values above are illustrative.

The field names and structural requirements are mandatory.

### EVAL-008 — Evaluation Actor Configuration

The evaluation actor endpoint must be enabled through an environment-controlled configuration flag.

When disabled, the endpoint must not permit actor generation.

When enabled for evaluation, it must support the expected evaluator workload without requiring undocumented setup steps.

Generated actors must:

- Have unique valid identities.
- Receive valid authentication tokens.
- Receive the appropriate roles.
- Be persisted or otherwise represented through approved normal application mechanisms.
- Be geographically suitable for the requested evaluation area.
- Receive the requested rider capacity.
- Remain subject to normal business rules.

### EVAL-009 — Rider Offer Retrieval

    GET /api/riders/:id/offers

Required response structure:

    {
      "offers": [
        {
          "offer_id": "...",
          "order_id": "..."
        }
      ]
    }

### EVAL-010 — Payment Webhook

    POST /api/payments/webhook

Required body:

    {
      "id": "...",
      "type": "payment.succeeded",
      "data": {
        "order_id": "...",
        "amount": 100.00
      }
    }

Required header:

    X-Signature: t=<unix_seconds>,v1=<hex_hmac>

Required signature algorithm:

    HMAC-SHA256(secret, "<t>.<raw body>")

Required evaluation deployment secret:

    whsec_aiopen_r2_test

### EVAL-011 — AI Support

    POST /api/support/ask

### EVAL-012 — API Documentation

    /docs

OpenAPI documentation must be accessible at the required path.

The documentation must accurately represent the implemented API.

### EVAL-013 — Contract Protection

The implementation must not replace required interfaces with:

- Alternative endpoint paths.
- Different JSON naming conventions.
- Undocumented required headers.
- Incompatible response wrappers.
- Different payment signature algorithms.
- Evaluation-only fake business responses.

Additional application endpoints are permitted when necessary for approved functionality.

---

## 22. Evaluation Workload and Success Criteria

### 22.1 City-Scale Workload

The target operating workload is approximately:

    50,000 orders per day.

This corresponds to approximately:

    0.58 orders per second on average.

Average daily throughput does not represent peak traffic.

The application must also handle the concurrent evaluation workload.

### 22.2 Automated Evaluation Workload

The original evaluation workload includes:

- 100 riders.
- 300 orders.
- Approximately two minutes of execution.

This represents an average order creation rate of:

    300 / 120 = 2.5 orders per second.

Rider location updates at five-second intervals for 100 active riders represent approximately:

    100 / 5 = 20 location updates per second.

Actual total request volume will be higher because the workload also includes:

- Payment webhooks.
- Restaurant status updates.
- Offer retrieval.
- Offer acceptance.
- Order retrieval.
- Tracking connections.

### 22.3 Mandatory Safety Outcomes

During evaluation:

- Double active assignments must remain zero.
- Rider capacity violations must remain zero.
- Invalid late offer acceptance must remain zero.
- Unauthorized state modifications must remain zero.
- Duplicate payment business effects must remain zero.

### 22.4 Capacity Interpretation

With 100 riders and a capacity of two, the maximum simultaneous active assignment count is:

    100 × 2 = 200 active assignments.

A workload containing 300 orders does not imply that all 300 orders can be simultaneously assigned.

The remaining orders must wait for capacity to become available unless additional riders are introduced.

The system must not violate capacity constraints merely to increase the assignment success count.

### 22.5 Performance Claims

Passing the evaluation workload demonstrates behavior under the tested conditions.

It does not independently establish unlimited scalability or full production readiness.

Claims concerning throughput, latency, and resource usage must be supported by measured results.

---

## 23. Evaluation Scoring

### 23.1 Mandatory Base Score

| Requirement | Evaluation area | Points |
|---|---|---:|
| M1 | Authentication and authorization | 10 |
| M2 | Order lifecycle and idempotency | 15 |
| M3 | Rider location and availability | 10 |
| M4 | Dispatch and concurrency | 20 |
| M5 | Real-time tracking and ETA | 15 |
| M6 | Payment processing | 10 |
| M7 | AI support | 10 |
| Engineering | Engineering quality and verification | 10 |
| Total | Mandatory base score | 100 |

### 23.2 Bonus Score

The original problem statement provides up to 30 additional bonus points for:

- Multi-order batching.
- Surge-aware assignment.
- Rate limiting.

The exact distribution of bonus points must follow the official evaluation rubric when available.

Do not invent individual bonus point allocations.

### 23.3 Engineering Evaluation

Engineering quality should be demonstrated through:

- Maintainable architecture.
- Appropriate module boundaries.
- Reliable database constraints.
- Concurrency-safe operations.
- Meaningful automated tests.
- Clear documentation.
- Reproducible application setup.
- Functional API documentation.
- Reliable deployment.
- Measured performance results.

### 23.4 Required Technical Walkthrough

The project must be prepared to explain:

1. How double rider assignment is prevented.
2. How late offer acceptance is rejected.
3. How rider capacity is protected under concurrency.
4. How asynchronous dispatch operates.
5. How frequent location updates are handled.
6. How location freshness is determined.
7. How duplicate payment events are handled.
8. How real-time tracking remains consistent.
9. How AI support retrieves actual application data.
10. How the system was verified under concurrent workloads.

---

## 24. Non-Functional Requirements

### NFR-001 — Security

The application must enforce authentication, authorization, resource ownership, input validation, secret protection, and secure external event verification.

Security failures must not expose protected application data.

### NFR-002 — Data Consistency

Durable business state must remain internally consistent under concurrent operations.

Temporary infrastructure failures must not permit invalid business state.

### NFR-003 — Reliability

Critical workflows must tolerate duplicate requests and repeated event delivery.

Recoverable infrastructure failures must not permanently lose eligible dispatch work.

### NFR-004 — Availability

The application should recover from temporary infrastructure failures without requiring manual correction of ordinary business records.

A dependency failure must produce an observable and controlled failure condition.

### NFR-005 — Performance

The application must support the specified evaluation workload.

HTTP request processing must not block on the full asynchronous dispatch workflow.

Proposed initial performance targets:

| Operation | Target p95 latency |
|---|---|
| Rider location update | 200 ms |
| Order retrieval | 300 ms |
| Rider offer retrieval | 300 ms |
| Order creation | 500 ms |
| Order status update | 500 ms |
| Offer acceptance | 500 ms |
| Payment webhook processing | 500 ms |
| Real-time event propagation | 1 second |

These are proposed measurement targets for a warmed application under the documented test workload.

They are not official evaluation thresholds or guaranteed production service levels.

AI provider latency is measured separately.

### NFR-006 — Scalability

The architecture must support increasing order volume, rider count, location update frequency, and worker concurrency without violating business invariants.

Correctness must not depend on a single application instance.

### NFR-007 — Maintainability

The implementation must follow approved engineering standards.

Business responsibilities must remain cohesive and appropriately separated.

Unnecessary duplication and speculative abstractions must be avoided.

### NFR-008 — Testability

Critical business rules must be independently verifiable.

Time-dependent behavior must support deterministic testing.

Concurrency guarantees must be tested using appropriate real infrastructure.

### NFR-009 — Observability

The application must provide sufficient operational information to investigate:

- Failed requests.
- Authentication failures.
- Invalid transitions.
- Dispatch failures.
- Offer expiration.
- Worker retries.
- Payment verification failures.
- Rider offline conditions.
- AI provider failures.
- Infrastructure connectivity failures.

Logs must not expose credentials or unnecessary sensitive information.

### NFR-010 — API Consistency

API behavior must remain consistent with the approved API contract.

Errors must be machine-readable and suitable for frontend and evaluator consumption.

### NFR-011 — Configuration

Environment-dependent configuration must be externalized.

Examples include:

- Database connectivity.
- Redis connectivity.
- JWT signing configuration.
- Payment webhook signing secret.
- Evaluation enablement.
- Dispatch radius.
- Retry policies.
- AI provider configuration.
- Delay thresholds.
- Allowed frontend origins.

### NFR-012 — Reproducibility

A developer must be able to build and run the application using documented setup procedures.

Dependency installation and database initialization must be reproducible.

### NFR-013 — Accessibility

The frontend must provide usable interfaces with:

- Keyboard navigation.
- Readable typography.
- Appropriate contrast.
- Clear validation feedback.
- Accessible form controls.
- Meaningful loading and error states.

### NFR-014 — Privacy

The application must expose only information required for the authorized operation.

Rider location, customer delivery information, and authentication data must be protected.

### NFR-015 — Resource Management

The application must avoid uncontrolled resource growth involving:

- Background workers.
- Database connections.
- SSE connections.
- Retry queues.
- Location history.
- Application logs.
- AI requests.
- Temporary application resources.

### NFR-016 — Time Consistency

Business timestamps must use a consistent authoritative time representation.

UTC is the proposed internal standard.

Frontend interfaces may display timestamps using the appropriate local timezone.

Time-dependent business decisions must not rely on inconsistent client clocks.

### NFR-017 — Graceful Failure

The application must distinguish:

- Invalid requests.
- Unauthorized operations.
- Business conflicts.
- Missing resources.
- Temporary infrastructure failures.
- Internal application failures.

Failures must not be misrepresented as successful operations.

---

## 25. Frontend Functional Requirements

The frontend must demonstrate the actual application workflows.

Detailed design and component requirements are maintained in `FRONTEND.md`.

### 25.1 General Requirements

The frontend must support:

- Responsive layouts.
- Light theme.
- Dark theme.
- Authentication.
- Role-specific navigation.
- Actual backend integration.
- Consistent loading states.
- Consistent error handling.
- Real-time connection handling.
- Accessible controls.

### 25.2 Customer Interface

The customer interface must support:

- Authentication.
- Order creation.
- Order history.
- Order details.
- Payment status visibility.
- Order cancellation when eligible.
- Live delivery tracking.
- Rider location visualization.
- ETA visibility.
- AI support.

A clearly identified demonstration payment workflow may be provided.

It must exercise the approved payment verification mechanism and must not directly set payment state from the browser.

### 25.3 Restaurant Interface

The restaurant interface must support:

- Authentication.
- Associated order listing.
- Order details.
- Payment status visibility.
- Acceptance of eligible orders.
- Marking orders ready.
- Eligible cancellation.
- Relevant fulfillment tracking.

### 25.4 Rider Interface

The rider interface must support:

- Authentication.
- Availability visibility.
- Location updates.
- Location simulation for demonstration.
- Current actionable offers.
- Offer expiration countdown.
- Offer acceptance.
- Assigned order listing.
- Pickup confirmation.
- Delivery confirmation.
- Current capacity visibility.

The displayed countdown is informational.

The backend remains authoritative for offer expiration.

### 25.5 Administrator Interface

The administrator interface must provide sufficient operational visibility into:

- Orders.
- Order statuses.
- Rider availability.
- Active assignments.
- Dispatch backlog.
- Expired offers.
- Delayed orders.
- Delay classifications.
- Relevant system metrics.

The administrator interface must not introduce unauthorized business-state overrides.

---

## 26. Cross-Requirement Edge Conditions

The following scenarios must be explicitly addressed.

Detailed test implementations belong to `TESTING.md`.

### 26.1 Authentication

- Missing authentication.
- Expired token.
- Malformed token.
- Invalid token signature.
- Incorrect role.
- Cross-user resource access.
- Cross-restaurant modification.
- Cross-rider modification.

### 26.2 Order Creation

- Missing idempotency key.
- Repeated equivalent request.
- Repeated conflicting request.
- Concurrent duplicate request.
- Invalid restaurant.
- Invalid delivery coordinates.
- Invalid total.
- Malformed request body.
- Temporary database failure.

### 26.3 Order Lifecycle

- Unpaid restaurant acceptance.
- Skipped fulfillment states.
- Repeated status update.
- Unauthorized status update.
- Concurrent status changes.
- Cancellation during dispatch.
- Cancellation during acceptance.
- Modification of terminal orders.

### 26.4 Rider Location

- Invalid latitude.
- Invalid longitude.
- Missing coordinates.
- Duplicate updates.
- Out-of-order updates.
- Rider offline boundary.
- Rider reconnecting.
- Offline rider with an active assignment.
- Unauthorized rider identity.

### 26.5 Dispatch

- No eligible riders.
- All riders at capacity.
- All riders offline.
- Riders outside dispatch radius.
- Equal-distance candidates.
- Duplicate dispatch events.
- Worker restart.
- Temporary queue failure.
- Cancelled order remaining in the queue.
- Order already assigned during retry.

### 26.6 Offer Acceptance

- Unknown offer.
- Offer belonging to another rider.
- Expired offer.
- Acceptance exactly at expiration.
- Acceptance immediately before expiration.
- Repeated acceptance.
- Concurrent acceptance.
- Rider capacity exhausted during acceptance.
- Rider becomes offline during acceptance.
- Order cancelled during acceptance.

### 26.7 Payment Processing

- Missing signature.
- Invalid signature.
- Modified request body.
- Invalid timestamp.
- Stale timestamp.
- Future timestamp outside tolerance.
- Unknown order.
- Incorrect amount.
- Duplicate event identifier.
- Conflicting event payload.
- Concurrent duplicate delivery.
- Payment after cancellation.
- Multiple success events for one order.

### 26.8 Real-Time Tracking

- Unauthorized subscription.
- Connection interruption.
- Reconnection after missed events.
- Duplicate events.
- Out-of-order events.
- Missing rider assignment.
- Stale rider location.
- Missing ETA information.
- Delivery completion.
- Order cancellation.
- Application restart.

### 26.9 AI Support

- Unknown order.
- Unauthorized order.
- Ambiguous order reference.
- Missing rider information.
- Missing ETA.
- Multiple delay conditions.
- No actual delay.
- Prompt injection.
- Invalid tool arguments.
- AI provider timeout.
- AI provider unavailable.
- Model response unsupported by retrieved data.

### 26.10 Evaluation

- Evaluation endpoint disabled.
- Invalid actor counts.
- Invalid rider capacity.
- Invalid evaluation coordinates.
- Large valid actor creation request.
- Repeated evaluation actor generation.
- Evaluation actor token validity.
- Concurrent evaluation workload.
- Capacity saturation.
- Incomplete fulfillment within the evaluation window.

---

## 27. Requirement Dependencies

| Requirement | Required dependencies |
|---|---|
| M1 | Project foundation |
| M2 | M1 and persistent domain state |
| M3 | M1 and rider domain state |
| M6 | M1 foundation, M2 order state |
| M4 | M2, M3, M6 |
| M5 | M2, M3, M4 |
| M7 | M1, M2, M3, M4, M5, M6 |
| G1 | Relevant mandatory implementation |
| G2 | Core end-to-end application workflows |
| B1 | M4, M5, G1 |
| B2 | M4, G1, G2 |
| B3 | Relevant API and security foundations |

Dependencies do not prevent isolated test-first development of independently defined components.

The complete implementation sequence belongs to `PLAN.md`.

---

## 28. Mandatory Release Readiness Criteria

Acciora must not be declared evaluation-ready until:

### Functional Readiness

- [ ] M1 is implemented and verified.
- [ ] M2 is implemented and verified.
- [ ] M3 is implemented and verified.
- [ ] M4 is implemented and verified.
- [ ] M5 is implemented and verified.
- [ ] M6 is implemented and verified.
- [ ] M7 is implemented and verified.

### Evaluation Compatibility

- [ ] Required API paths remain unchanged.
- [ ] Required JSON field names remain compatible.
- [ ] Idempotency-Key behavior is verified.
- [ ] Evaluation actor generation is verified.
- [ ] Evaluation actor tokens are verified.
- [ ] Rider offer retrieval is verified.
- [ ] Payment signature compatibility is verified.
- [ ] Required order response fields are verified.
- [ ] SSE tracking is verified.
- [ ] OpenAPI documentation is available at /docs.

### Engineering Readiness

- [ ] Critical concurrency tests pass.
- [ ] No duplicate active assignments are observed.
- [ ] No rider capacity violations are observed.
- [ ] Required security tests pass.
- [ ] Required integration tests pass.
- [ ] Applicable coverage gates pass.
- [ ] Application builds successfully.
- [ ] Database migrations execute successfully.
- [ ] Required infrastructure connectivity is verified.

### Demonstration Readiness

- [ ] Customer workflow is functional.
- [ ] Restaurant workflow is functional.
- [ ] Rider workflow is functional.
- [ ] Administrator workflow is functional.
- [ ] Real-time tracking is demonstrable.
- [ ] Genuine AI support is demonstrable.
- [ ] Workload simulator is reproducible.
- [ ] Evaluation workload results are recorded.
- [ ] Deployment health is verified.
- [ ] Technical walkthrough is prepared.

### Version Control Readiness

- [ ] Implementation and tests are committed together.
- [ ] Required TDD verification is complete before commits.
- [ ] Verified commits are pushed.
- [ ] Applicable CI checks pass.
- [ ] No credentials are committed.
- [ ] Repository documentation is accurate.

---

## 29. Proposed Business Decisions Requiring Approval

The following decisions extend or clarify the original problem statement.

They must be approved before implementation is considered authorized.

| ID | Decision | Proposed default |
|---|---|---|
| DEC-001 | Currency | INR |
| DEC-002 | Standard rider capacity | 2 |
| DEC-003 | Dispatch trigger | Paid order reaches ACCEPTED |
| DEC-004 | Initial dispatch radius | 5 km |
| DEC-005 | Offer strategy | One actionable offer per order |
| DEC-006 | Customer cancellation | PLACED only |
| DEC-007 | Restaurant cancellation | PLACED or ACCEPTED |
| DEC-008 | Cancellation from READY | Prohibited |
| DEC-009 | Offer expiration boundary | Expired at age >= 30 seconds |
| DEC-010 | Rider offline boundary | Offline at age >= 60 seconds |
| DEC-011 | Webhook timestamp tolerance | 300 seconds |
| DEC-012 | Repeated status request | Authorized idempotent response |
| DEC-013 | Repeated successful acceptance | Return existing result when appropriate |
| DEC-014 | No eligible riders | Preserve order and retry |
| DEC-015 | Late payment after cancellation | Record verified payment without reopening order |
| DEC-016 | Internal time standard | UTC |
| DEC-017 | AI delay thresholds | Defaults defined in M7.8 |
| DEC-018 | AI permissions | Read-only |
| DEC-019 | ETA without sufficient data | Unavailable or explicitly provisional |
| DEC-020 | Performance targets | Proposed targets in NFR-005 |
| DEC-021 | Real-time transport | SSE |
| DEC-022 | Administrative overrides | Excluded |
| DEC-023 | Real payment settlement | Excluded |
| DEC-024 | Idempotency scope | Customer + operation + key |

The owner may approve these decisions individually or collectively.

Decisions explicitly approved in previous project discussions do not require redundant confirmation when that approval is reliably available.

Do not treat an unapproved proposal as an immutable mandatory evaluation requirement.

---

## 30. Requirement Change Control

Changes to approved requirements must be deliberate and traceable.

When a requirement changes:

1. Identify the affected requirement identifier.
2. Describe the requested change.
3. Evaluate evaluation compatibility.
4. Identify affected architecture and API contracts.
5. Identify affected tests.
6. Obtain approval when required.
7. Update the authoritative requirement.
8. Update dependent documentation where necessary.
9. Implement the change using TDD.
10. Verify the complete affected behavior.
11. Commit and push only after applicable verification.

Do not silently modify mandatory evaluation requirements.

Do not create contradictory specifications across documents.

---

## 31. Final Requirement Directive

Acciora must demonstrate a complete and reliable food delivery workflow.

A successful demonstration is not sufficient if concurrency, authorization, payment integrity, or state consistency is incorrect.

The implementation must preserve the mandatory evaluation contracts while providing genuine asynchronous dispatch, reliable rider assignment, real-time tracking, secure payment processing, and grounded AI support.

No optional feature may weaken the mandatory system invariants.

All completion claims must be supported by actual verification evidence.
