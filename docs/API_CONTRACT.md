
# Acciora — API Contract and Integration Specification

## 1. Document Authority

This document defines the external interface of Acciora.

This is the contract specification, not a record that every endpoint and optional behavior has been verified in the live deployment. For dated verification and known discrepancies, see [PLAN.md](PLAN.md); the running service also exposes its generated OpenAPI documentation at `/docs`.

All backend controllers, frontend API clients, integration tests, evaluation hooks, and simulator scripts must follow this contract.

Related documents:

| Document | Responsibility |
|---|---|
| AGENTS.md | Agent operating instructions |
| REQUIREMENTS.md | Business requirements and acceptance criteria |
| ARCHITECTURE.md | Technical implementation and data ownership |
| ENGINEERING.md | Engineering standards and configuration |
| TESTING.md | Verification strategy and test scenarios |
| FRONTEND.md | Frontend implementation and UX |
| PLAN.md | Implementation sequence and progress |

### 1.1 Contract Precedence

When a conflict occurs:

1. Original hackathon problem statement.
2. Approved business requirements.
3. Mandatory evaluator API contracts.
4. Additional API contracts defined in this document.
5. Implementation convenience.

Do not modify mandatory endpoints, field names, HTTP methods, or response structures to simplify implementation.

Resolve contradictions before implementing the affected requirement.

---

## 2. API Design Standards

### 2.1 Base URLs

Local backend:

    http://localhost:8080

Local frontend:

    http://localhost:5173

API prefix:

    /api

OpenAPI documentation:

    /docs

Machine-readable OpenAPI specification:

    /v3/api-docs

The deployed backend URL must be configurable.

Do not hardcode deployed URLs in frontend components or simulator scripts.

### 2.2 API Versioning

The mandatory API uses `/api` without a version prefix.

Do not introduce `/api/v1` as a replacement for mandatory endpoints.

Formal API versioning is outside the initial project scope.

### 2.3 Data Representation

| Data | Representation |
|---|---|
| Identifiers | UUID strings |
| JSON field names | snake_case |
| Java field names | camelCase |
| TypeScript domain fields | Consistent frontend convention |
| Timestamps | ISO 8601 UTC |
| Monetary amounts | JSON numbers, BigDecimal internally |
| Coordinates | Decimal numbers |
| Enumerations | Uppercase strings |
| Boolean values | true or false |
| Duration | Explicit seconds or minutes suffix |
| Distance | Explicit meters or kilometers suffix |

Example timestamp:

    2026-12-22T10:30:00Z

Configure JSON serialization consistently.

Do not rename mandatory evaluator fields through custom serialization.

### 2.4 Content Types

Standard JSON requests:

    Content-Type: application/json
    Accept: application/json

Tracking requests:

    Accept: text/event-stream

Payment webhooks:

    Content-Type: application/json
    X-Signature: t=<timestamp>,v1=<signature>

### 2.5 Response Conventions

Successful resource responses return the resource directly.

Example:

```json
{
  "id": "e8eacfd1-0ea1-4a30-8a16-6f43a0eb2493",
  "status": "PLACED",
  "total": 450.00
}
```

Do not wrap mandatory responses inside arbitrary envelopes such as:

```json
{
  "success": true,
  "data": {}
}
```

Collection endpoints may use named collection fields.

Mandatory evaluator collection fields must remain unchanged.

---

## 3. Authentication and Authorization

### 3.1 Authentication Header

Protected endpoints require:

    Authorization: Bearer <access_token>

Use JWT access tokens issued by the backend.

Authentication must be enforced through Spring Security.

Business-level authorization and resource ownership must be enforced within application services.

### 3.2 JWT Claims

Proposed claims:

```json
{
  "sub": "user-uuid",
  "role": "RIDER",
  "actor_id": "rider-uuid",
  "iat": 1797935400,
  "exp": 1797937200,
  "iss": "acciora",
  "jti": "token-uuid"
}
```

Definitions:

- sub: authenticated user identifier.
- role: assigned application role.
- actor_id: associated customer, restaurant, or rider identifier.
- iat: token issuance timestamp.
- exp: token expiration timestamp.
- iss: expected token issuer.
- jti: unique token identifier.

Do not assume user identifiers and actor identifiers are interchangeable.

Validate token signature, expiration, issuer, and required claims.

### 3.3 Supported Roles

| Role | Responsibility |
|---|---|
| CUSTOMER | Create, view, cancel and track owned orders |
| RESTAURANT | Manage orders belonging to the restaurant |
| RIDER | Update location, receive offers and fulfill assignments |
| ADMIN | Authorized operational visibility and management |

Administrative access must not bypass order lifecycle invariants.

### 3.4 Authentication Failures

| Condition | HTTP status |
|---|---|
| Missing token | 401 |
| Malformed token | 401 |
| Expired token | 401 |
| Invalid signature | 401 |
| Disabled account | 401 or approved security policy |
| Valid token with insufficient role | 403 |
| Resource ownership violation | 404 for concealed resources |

Return `WWW-Authenticate: Bearer` for applicable authentication failures.

Do not expose token verification internals.

### 3.5 Public Endpoints

The following endpoints do not require ordinary JWT authentication:

- POST /api/auth/register
- POST /api/auth/login
- POST /api/payments/webhook
- POST /api/eval/actors, only when evaluation mode is enabled
- GET /docs and its required documentation assets
- GET /v3/api-docs
- Approved health endpoints

Payment webhook authentication is handled through signature verification.

Evaluation actor generation is controlled through environment configuration.

---

## 4. Standard Error Contract

All JSON API errors must follow a consistent structure.

Example:

```json
{
  "timestamp": "2026-12-22T10:30:00Z",
  "status": 409,
  "code": "INVALID_ORDER_TRANSITION",
  "message": "The requested order transition is not permitted.",
  "path": "/api/orders/order-uuid/status",
  "request_id": "request-uuid",
  "details": []
}
```

Validation error:

```json
{
  "timestamp": "2026-12-22T10:30:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed.",
  "path": "/api/riders/rider-uuid/location",
  "request_id": "request-uuid",
  "details": [
    {
      "field": "lat",
      "message": "Latitude must be between -90 and 90."
    }
  ]
}
```

### 4.1 HTTP Status Codes

| Status | Usage |
|---|---|
| 200 | Successful retrieval, update or acknowledgment |
| 201 | Resource creation |
| 204 | Successful operation without response body |
| 400 | Malformed request or invalid input |
| 401 | Authentication or webhook signature failure |
| 403 | Insufficient permission |
| 404 | Missing or concealed resource |
| 409 | Business conflict or incompatible current state |
| 413 | Request payload exceeds configured limit |
| 415 | Unsupported content type |
| 429 | Rate limit exceeded |
| 500 | Unexpected internal failure |
| 503 | Temporarily unavailable dependency |

### 4.2 Application Error Codes

| Code | HTTP status |
|---|---|
| VALIDATION_ERROR | 400 |
| MALFORMED_REQUEST | 400 |
| INVALID_CREDENTIALS | 401 |
| AUTHENTICATION_REQUIRED | 401 |
| INVALID_TOKEN | 401 |
| TOKEN_EXPIRED | 401 |
| ACCESS_DENIED | 403 |
| RESOURCE_NOT_FOUND | 404 |
| ORDER_NOT_FOUND | 404 |
| RIDER_NOT_FOUND | 404 |
| RESTAURANT_NOT_FOUND | 404 |
| OFFER_NOT_FOUND | 404 |
| EMAIL_ALREADY_EXISTS | 409 |
| INVALID_ORDER_TRANSITION | 409 |
| PAYMENT_REQUIRED | 409 |
| PAYMENT_AMOUNT_MISMATCH | 409 |
| PAYMENT_EVENT_CONFLICT | 409 |
| IDEMPOTENCY_KEY_CONFLICT | 409 |
| RESTAURANT_UNAVAILABLE | 409 |
| OFFER_EXPIRED | 409 |
| OFFER_NOT_PENDING | 409 |
| RIDER_CAPACITY_EXCEEDED | 409 |
| RIDER_UNAVAILABLE | 409 |
| RIDER_OFFLINE | 409 |
| ORDER_ALREADY_ASSIGNED | 409 |
| ORDER_NOT_ASSIGNABLE | 409 |
| INVALID_WEBHOOK_SIGNATURE | 401 |
| WEBHOOK_TIMESTAMP_EXPIRED | 401 |
| RATE_LIMIT_EXCEEDED | 429 |
| LOCATION_SERVICE_UNAVAILABLE | 503 |
| TRACKING_UNAVAILABLE | 503 |
| AI_SERVICE_UNAVAILABLE | 503 |
| SERVICE_UNAVAILABLE | 503 |
| INTERNAL_ERROR | 500 |

Do not create multiple error codes for the same failure without justification.

### 4.3 Error Handling Rules

- Use centralized exception handling.
- Apply consistent errors to Spring Security failures.
- Never expose stack traces, SQL statements or credentials.
- Do not return HTTP 200 for failed business operations.
- Include request correlation identifiers.
- Keep messages readable and actionable.
- Frontend logic must use error codes rather than matching message text.

---

## 5. Endpoint Registry

### 5.1 Mandatory Evaluator Endpoints

These endpoints are mandatory and must not be removed or renamed.

| Method | Endpoint | Responsibility |
|---|---|---|
| POST | /api/orders | Create order with idempotency |
| POST | /api/orders/{id}/status | Update order lifecycle |
| GET | /api/orders/{id} | Retrieve order |
| GET | /api/orders/{id}/track | Real-time SSE tracking |
| POST | /api/riders/{id}/location | Submit rider coordinates |
| GET | /api/riders/{id}/offers | Retrieve pending offers |
| POST | /api/riders/{id}/offers/{offerId}/accept | Accept rider offer |
| POST | /api/payments/webhook | Verify and process payment |
| POST | /api/eval/actors | Generate evaluation actors |
| POST | /api/support/ask | AI-powered support |
| GET | /docs | OpenAPI documentation |

### 5.2 Supporting Application Endpoints

| Method | Endpoint |
|---|---|
| POST | /api/auth/register |
| POST | /api/auth/login |
| GET | /api/auth/me |
| GET | /api/restaurants |
| GET | /api/restaurants/{id} |
| GET | /api/orders |
| GET | /api/riders/{id} |
| GET | /api/riders/{id}/assignments |
| PATCH | /api/riders/{id}/availability |
| GET | /api/admin/overview |
| GET | /api/admin/orders |
| GET | /api/admin/delays |
| GET | /actuator/health |

Supporting endpoints must be implemented only when required by the approved plan.

Do not introduce duplicate endpoints for equivalent functionality.

---

## 6. Authentication Endpoints

### 6.1 Register

    POST /api/auth/register

Authentication: Public.

Request:

```json
{
  "email": "customer@example.com",
  "password": "ExampleSecurePassword123!",
  "display_name": "Demo Customer",
  "role": "CUSTOMER"
}
```

Validation:

| Field | Requirement |
|---|---|
| email | Required, valid, maximum 255 characters |
| password | Required, proposed 12–128 characters |
| display_name | Required, 2–120 characters |
| role | Publicly permitted registration role |

Public registration defaults to CUSTOMER.

Do not permit unrestricted ADMIN, RESTAURANT or RIDER privilege creation.

Restaurant and rider provisioning must use approved administrative, seed, or evaluation workflows.

Response: 201 Created.

```json
{
  "id": "user-uuid",
  "actor_id": "customer-uuid",
  "email": "customer@example.com",
  "display_name": "Demo Customer",
  "role": "CUSTOMER"
}
```

Errors:

- 400 VALIDATION_ERROR
- 403 ACCESS_DENIED
- 409 EMAIL_ALREADY_EXISTS

### 6.2 Login

    POST /api/auth/login

Authentication: Public.

Request:

```json
{
  "email": "customer@example.com",
  "password": "ExampleSecurePassword123!"
}
```

Response: 200 OK.

```json
{
  "access_token": "signed-jwt",
  "token_type": "Bearer",
  "expires_in": 1800,
  "user": {
    "id": "user-uuid",
    "actor_id": "customer-uuid",
    "display_name": "Demo Customer",
    "role": "CUSTOMER"
  }
}
```

Token lifetime must follow ENGINEERING.md.

Invalid credentials must produce a generic error.

Do not disclose whether an email address exists.

### 6.3 Current User

    GET /api/auth/me

Authentication: Any authenticated role.

Response: 200 OK.

```json
{
  "id": "user-uuid",
  "actor_id": "rider-uuid",
  "email": "rider@example.com",
  "display_name": "Demo Rider",
  "role": "RIDER",
  "enabled": true
}
```

Do not return password hashes, signing secrets or internal security metadata.

---

## 7. Restaurant Endpoints

### 7.1 List Restaurants

    GET /api/restaurants

Authentication: Public or authenticated according to approved access policy.

Optional query parameters:

| Parameter | Default | Description |
|---|---|---|
| page | 0 | Zero-based page |
| size | 20 | Results per page |
| search | None | Case-insensitive name search |
| accepting_orders | true | Availability filter |

Response: 200 OK.

```json
{
  "restaurants": [
    {
      "id": "restaurant-uuid",
      "name": "Acciora Demo Kitchen",
      "lat": 21.1458,
      "lng": 79.0882,
      "address": "Demo Restaurant Address",
      "accepting_orders": true
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1
}
```

Disabled restaurants must not appear in ordinary customer discovery.

### 7.2 Restaurant Details

    GET /api/restaurants/{id}

Response: 200 OK.

```json
{
  "id": "restaurant-uuid",
  "name": "Acciora Demo Kitchen",
  "lat": 21.1458,
  "lng": 79.0882,
  "address": "Demo Restaurant Address",
  "accepting_orders": true
}
```

A full restaurant menu management subsystem is not mandatory.

Do not expand this endpoint into unrelated restaurant management features.

---

## 8. Order Endpoints

### 8.1 Create Order — Mandatory

    POST /api/orders

Authentication: CUSTOMER.

Required headers:

    Authorization: Bearer <customer_token>
    Idempotency-Key: <unique_operation_key>
    Content-Type: application/json

Proposed baseline request:

```json
{
  "restaurant_id": "restaurant-uuid",
  "total": 450.00,
  "delivery_lat": 21.1502,
  "delivery_lng": 79.0921,
  "delivery_address": "Demo Customer Address"
}
```

Optional item-based representation, when implemented:

```json
{
  "restaurant_id": "restaurant-uuid",
  "total": 450.00,
  "delivery_lat": 21.1502,
  "delivery_lng": 79.0921,
  "delivery_address": "Demo Customer Address",
  "items": [
    {
      "name": "Paneer Rice Bowl",
      "quantity": 2,
      "unit_price": 225.00
    }
  ]
}
```

The original evaluator request schema takes precedence if it specifies additional or different fields.

Do not require optional item details from evaluator clients.

### 8.2 Order Creation Validation

| Field | Rule |
|---|---|
| restaurant_id | Required valid restaurant identifier |
| total | Required, valid non-negative monetary amount |
| delivery_lat | Required, between -90 and 90 |
| delivery_lng | Required, between -180 and 180 |
| delivery_address | Optional, maximum 500 characters |
| items | Optional bounded collection |
| quantity | Positive integer when items supplied |
| unit_price | Valid non-negative monetary amount |

Use BigDecimal for all monetary comparisons.

If item-based pricing is implemented, validate the submitted total against the calculated item total.

For evaluator-compatible orders without a menu catalog, treat the submitted total as the declared immutable order amount.

This does not constitute production-grade merchant price verification.

Do not accept customer_id, payment_status, rider_id or initial status as authoritative client input.

Derive customer identity from authentication.

### 8.3 Successful Creation

Response: 201 Created.

Headers:

    Location: /api/orders/{order_id}

Body:

```json
{
  "id": "order-uuid",
  "customer_id": "customer-uuid",
  "restaurant_id": "restaurant-uuid",
  "status": "PLACED",
  "payment_status": "PENDING",
  "total": 450.00,
  "currency": "INR",
  "rider_id": null,
  "pickup": {
    "lat": 21.1458,
    "lng": 79.0882
  },
  "delivery": {
    "lat": 21.1502,
    "lng": 79.0921,
    "address": "Demo Customer Address"
  },
  "created_at": "2026-12-22T10:30:00Z",
  "updated_at": "2026-12-22T10:30:00Z"
}
```

Mandatory response fields:

- id
- status
- total

These fields must remain at the top level.

### 8.4 Idempotency-Key Contract

Requirements:

- Header is mandatory for order creation.
- Proposed maximum length: 255 characters.
- Empty or whitespace-only values are invalid.
- Scope keys by authenticated customer and operation.
- Persist keys durably.
- Compare normalized request fingerprints.

| Situation | Result |
|---|---|
| New key and valid request | Create order |
| Same key and equivalent payload | Replay original successful response |
| Same key and different payload | 409 IDEMPOTENCY_KEY_CONFLICT |
| Same key used by another customer | Independent operation |
| Concurrent equivalent requests | Exactly one order created |
| Original transaction rolls back | Key becomes eligible for retry |

An idempotent replay returns the original status and body.

Optional response header:

    Idempotency-Replayed: true

Do not create another order because the original response was lost.

### 8.5 Order Creation Errors

- 400 VALIDATION_ERROR
- 401 AUTHENTICATION_REQUIRED
- 403 ACCESS_DENIED
- 404 RESTAURANT_NOT_FOUND
- 409 RESTAURANT_UNAVAILABLE
- 409 IDEMPOTENCY_KEY_CONFLICT
- 503 SERVICE_UNAVAILABLE

### 8.6 Retrieve Order — Mandatory

    GET /api/orders/{id}

Authentication: Required.

Authorized access:

- Customer owning the order.
- Restaurant responsible for the order.
- Rider assigned to the order, subject to lifecycle and privacy policy.
- Administrator.

Response: 200 OK.

```json
{
  "id": "order-uuid",
  "customer_id": "customer-uuid",
  "restaurant_id": "restaurant-uuid",
  "rider_id": "rider-uuid",
  "status": "PICKED_UP",
  "payment_status": "PAID",
  "total": 450.00,
  "currency": "INR",
  "pickup": {
    "lat": 21.1458,
    "lng": 79.0882
  },
  "delivery": {
    "lat": 21.1502,
    "lng": 79.0921
  },
  "created_at": "2026-12-22T10:30:00Z",
  "accepted_at": "2026-12-22T10:31:00Z",
  "ready_at": "2026-12-22T10:42:00Z",
  "picked_up_at": "2026-12-22T10:44:00Z",
  "delivered_at": null,
  "cancelled_at": null,
  "updated_at": "2026-12-22T10:44:00Z"
}
```

Return only fields permitted for the authenticated role.

Pending rider offers do not grant unrestricted access to customer information.

Unauthorized access to concealed orders returns 404.

### 8.7 Update Order Status — Mandatory

    POST /api/orders/{id}/status

Authentication: Required.

Request:

```json
{
  "status": "ACCEPTED"
}
```

Cancellation example:

```json
{
  "status": "CANCELLED",
  "reason": "Customer requested cancellation"
}
```

Supported lifecycle values:

- PLACED
- ACCEPTED
- READY
- PICKED_UP
- DELIVERED
- CANCELLED

### 8.8 Transition Authorization

| Current status | Requested status | Authorized actor |
|---|---|---|
| PLACED | ACCEPTED | Owning restaurant |
| ACCEPTED | READY | Owning restaurant |
| READY | PICKED_UP | Assigned rider |
| PICKED_UP | DELIVERED | Assigned rider |
| PLACED | CANCELLED | Approved customer or restaurant |
| ACCEPTED | CANCELLED | According to approved cancellation policy |

The approved transition and cancellation matrix in REQUIREMENTS.md is authoritative.

Administrative operations must use approved permissions and preserve all lifecycle invariants.

### 8.9 Status Transition Processing

```mermaid
flowchart TD
    A[Status update request] --> B[Authenticate actor]
    B --> C[Authorize resource access]
    C --> D[Lock current order]
    D --> E{Requested state already current?}
    E -- Yes --> F[Return current state without duplicate effects]
    E -- No --> G{Legal transition?}
    G -- No --> H[409 Conflict]
    G -- Yes --> I[Validate payment and assignment prerequisites]
    I --> J[Persist transition and history]
    J --> K[Persist required outbox event]
    K --> L[Commit transaction]
    L --> M[Return updated order]
```

Rules:

- Payment must be confirmed before restaurant acceptance.
- Pickup requires an active assignment belonging to the caller.
- Delivery requires the assigned rider and valid previous state.
- Repeated authorized requests must not duplicate side effects.
- Terminal orders cannot return to active states.
- Dispatch processing must not execute inside this HTTP request.
- Cancellation and delivery must release applicable capacity atomically.

Response: 200 OK.

Return the updated order representation defined in Section 8.6.

Errors:

- 400 VALIDATION_ERROR
- 403 ACCESS_DENIED
- 404 ORDER_NOT_FOUND
- 409 INVALID_ORDER_TRANSITION
- 409 PAYMENT_REQUIRED
- 409 ORDER_NOT_ASSIGNABLE

### 8.10 List Orders

    GET /api/orders

Authentication: Required.

Results are scoped automatically by role.

| Role | Visible orders |
|---|---|
| CUSTOMER | Own orders |
| RESTAURANT | Orders belonging to restaurant |
| RIDER | Authorized assigned orders |
| ADMIN | Authorized operational orders |

Optional parameters:

| Parameter | Description |
|---|---|
| page | Zero-based page number |
| size | Page size, default 20, maximum 100 |
| status | Filter by order lifecycle |
| payment_status | Filter by payment status |
| from | Inclusive creation timestamp |
| to | Inclusive creation timestamp |
| sort | `created_at,asc` or `created_at,desc` (only approved field and directions) |

Default ordering:

    created_at,desc

For example, `GET /api/orders?sort=created_at%2Casc` lists oldest first within the caller's authorized scope. Unsupported fields or directions return `400 VALIDATION_ERROR`.

Response:

```json
{
  "orders": [
    {
      "id": "order-uuid",
      "status": "PLACED",
      "payment_status": "PENDING",
      "total": 450.00,
      "restaurant_id": "restaurant-uuid",
      "created_at": "2026-12-22T10:30:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1
}
```

Empty results return an empty array, not null or 404.

---

## 9. Rider Endpoints

### 9.1 Submit Rider Location — Mandatory

    POST /api/riders/{id}/location

Authentication: RIDER.

The authenticated rider must match the path identifier.

Request:

```json
{
  "lat": 21.1465,
  "lng": 79.0890
}
```

Optional metadata:

```json
{
  "lat": 21.1465,
  "lng": 79.0890,
  "timestamp": "2026-12-22T10:35:00Z",
  "heading": 90,
  "speed_kmh": 24.5
}
```

Mandatory location submissions must work with lat and lng alone.

Validation:

| Field | Rule |
|---|---|
| lat | Required, finite, -90 to 90 |
| lng | Required, finite, -180 to 180 |
| timestamp | Optional valid timestamp |
| heading | Optional, 0 inclusive to 360 exclusive |
| speed_kmh | Optional, finite and non-negative |

Server receipt time determines rider freshness.

Do not allow arbitrary future client timestamps to extend online status.

Do not overwrite a newer location with an older timestamped update.

Response: 200 OK.

```json
{
  "rider_id": "rider-uuid",
  "lat": 21.1465,
  "lng": 79.0890,
  "online": true,
  "updated_at": "2026-12-22T10:35:00Z"
}
```

Rules:

- Expected update interval is five seconds.
- Rider becomes offline after the approved 60-second threshold.
- Location processing must not synchronously run dispatch.
- Location freshness is independent of rider capacity.
- Location updates must not implicitly enable unavailable riders.
- Return 503 when the authoritative location write fails.
- Do not report successful storage when Redis rejected the write.

### 9.2 Retrieve Rider Profile

    GET /api/riders/{id}

Authentication: Owning RIDER or ADMIN.

Response:

```json
{
  "id": "rider-uuid",
  "display_name": "Demo Rider",
  "capacity": 2,
  "active_assignments": 1,
  "available_capacity": 1,
  "available": true,
  "online": true,
  "last_seen_at": "2026-12-22T10:35:00Z"
}
```

available_capacity is derived from authoritative database state.

Online status is derived from location freshness.

### 9.3 Update Rider Availability

    PATCH /api/riders/{id}/availability

Authentication: Owning RIDER.

Request:

```json
{
  "available": false
}
```

Response:

```json
{
  "id": "rider-uuid",
  "available": false,
  "online": true,
  "capacity": 2,
  "active_assignments": 1,
  "available_capacity": 1
}
```

Going unavailable prevents new assignments.

It does not automatically cancel active deliveries.

Outstanding offers must be rejected upon acceptance if the rider is no longer eligible.

### 9.4 Retrieve Pending Offers — Mandatory

    GET /api/riders/{id}/offers

Authentication: Owning RIDER.

Response: 200 OK.

```json
{
  "offers": [
    {
      "offer_id": "offer-uuid",
      "order_id": "order-uuid",
      "restaurant_id": "restaurant-uuid",
      "status": "PENDING",
      "distance_meters": 850,
      "created_at": "2026-12-22T10:35:00Z",
      "expires_at": "2026-12-22T10:35:30Z",
      "pickup": {
        "lat": 21.1458,
        "lng": 79.0882
      }
    }
  ]
}
```

Mandatory response structure:

```json
{
  "offers": [
    {
      "offer_id": "offer-uuid",
      "order_id": "order-uuid"
    }
  ]
}
```

Additional fields are permitted if they do not break compatibility.

Rules:

- Only currently actionable offers are returned.
- Expired offers must be excluded even before cleanup runs.
- Offers belonging to another rider must never be returned.
- Return offers ordered by creation time and stable identifier.
- Do not expose unnecessary customer details before assignment.

No pending offers:

```json
{
  "offers": []
}
```

### 9.5 Accept Rider Offer — Mandatory

    POST /api/riders/{id}/offers/{offerId}/accept

Authentication: Owning RIDER.

Request body: Not required.

An empty JSON object may be accepted.

```json
{}
```

The operation must not require the caller to submit order_id, capacity, expiry or assignment status.

Derive these values from the authoritative offer record.

Response: 200 OK.

```json
{
  "offer_id": "offer-uuid",
  "order_id": "order-uuid",
  "rider_id": "rider-uuid",
  "assignment_id": "assignment-uuid",
  "status": "ACCEPTED",
  "assigned_at": "2026-12-22T10:35:12Z",
  "capacity": 2,
  "active_assignments": 1,
  "available_capacity": 1
}
```

The status field represents offer acceptance, not an order lifecycle transition.

### 9.6 Acceptance Outcomes

| Situation | Expected result |
|---|---|
| Valid pending offer | 200 and assignment created |
| Repeated successful acceptance | 200, same assignment, no duplicate |
| Offer expired | 409 OFFER_EXPIRED |
| Offer invalidated | 409 OFFER_NOT_PENDING |
| Offer belongs to another rider | 404 OFFER_NOT_FOUND |
| Rider has no remaining capacity | 409 RIDER_CAPACITY_EXCEEDED |
| Rider unavailable | 409 RIDER_UNAVAILABLE |
| Rider offline | 409 RIDER_OFFLINE |
| Order assigned elsewhere | 409 ORDER_ALREADY_ASSIGNED |
| Order cancelled or terminal | 409 ORDER_NOT_ASSIGNABLE |

A successful replay must return the existing assignment without creating another one.

If that assignment has subsequently terminated, the response must not imply that it is newly active.

### 9.7 Concurrent Acceptance Guarantees

```mermaid
sequenceDiagram
    participant A as Request A
    participant B as Request B
    participant API as Acceptance Service
    participant DB as PostgreSQL

    A->>API: Accept offer
    B->>API: Accept competing offer
    API->>DB: Acquire canonical row locks
    DB-->>API: First operation obtains locks
    API->>DB: Validate and commit assignment
    API-->>A: 200 Success
    DB-->>API: Second operation obtains locks
    API->>DB: Revalidate current state
    API-->>B: 409 Conflict or idempotent replay
```

Competing requests must never create multiple active assignments for the same order.

Capacity enforcement must remain correct when a rider accepts offers for different orders concurrently.

The HTTP response must only report successful acceptance after the transaction commits.

### 9.8 Retrieve Rider Assignments

    GET /api/riders/{id}/assignments

Authentication: Owning RIDER or ADMIN.

Optional filters:

- status
- page
- size

Response:

```json
{
  "assignments": [
    {
      "id": "assignment-uuid",
      "order_id": "order-uuid",
      "status": "ACTIVE",
      "order_status": "READY",
      "assigned_at": "2026-12-22T10:35:12Z",
      "pickup": {
        "lat": 21.1458,
        "lng": 79.0882
      },
      "delivery": {
        "lat": 21.1502,
        "lng": 79.0921
      }
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1
}
```

---

## 10. Payment Webhook — Mandatory

### 10.1 Endpoint

    POST /api/payments/webhook

Ordinary JWT authentication: Not required.

Required signature header:

    X-Signature: t=<unix_seconds>,v1=<hex_signature>

Content type:

    application/json

Mandatory evaluator request:

```json
{
  "id": "payment-event-001",
  "type": "payment.succeeded",
  "data": {
    "order_id": "order-uuid",
    "amount": 450.00
  }
}
```

Do not require additional fields such as currency, provider transaction ID or customer token from the evaluator.

Currency may be derived from the existing order.

### 10.2 Evaluation Signing Secret

The problem statement specifies:

    whsec_aiopen_r2_test

Configure this value through the deployed evaluation environment.

Proposed environment variable:

    PAYMENT_WEBHOOK_SECRET

Do not hardcode the secret in application logic.

Do not use the evaluation secret as a real production payment credential.

### 10.3 Signature Algorithm

The signature is calculated using:

    HMAC-SHA256(secret, timestamp + "." + raw_body)

Where:

- timestamp is the exact timestamp string from the header.
- raw_body is the original HTTP request body.
- secret is the configured webhook signing secret.
- Result is encoded as hexadecimal.

Do not parse and reserialize JSON before signature verification.

Whitespace, field ordering and encoding differences affect the signature.

### 10.4 Reference Signing Implementation

Python example for simulator and evaluator-compatible testing:

```python
import hashlib
import hmac
import json
import time

secret = "whsec_aiopen_r2_test"

payload = {
    "id": "payment-event-001",
    "type": "payment.succeeded",
    "data": {
        "order_id": "order-uuid",
        "amount": 450.00
    }
}

raw_body = json.dumps(
    payload,
    separators=(",", ":")
).encode("utf-8")

timestamp = str(int(time.time()))

signed_payload = (
    timestamp.encode("utf-8")
    + b"."
    + raw_body
)

signature = hmac.new(
    secret.encode("utf-8"),
    signed_payload,
    hashlib.sha256
).hexdigest()

headers = {
    "Content-Type": "application/json",
    "X-Signature": f"t={timestamp},v1={signature}"
}
```

The exact raw_body bytes used for signing must be sent in the HTTP request.

Do not sign one representation and send another through automatic JSON serialization.

### 10.5 Verification Workflow

```mermaid
flowchart TD
    A[Receive webhook] --> B[Read raw request bytes]
    B --> C[Parse signature header]
    C --> D[Validate timestamp]
    D --> E[Calculate HMAC-SHA256]
    E --> F{Constant-time signature match?}
    F -- No --> G[401 Unauthorized]
    F -- Yes --> H[Parse verified JSON]
    H --> I[Validate event fields]
    I --> J[Check event identity and order]
    J --> K[Process payment atomically]
    K --> L[Return acknowledgment]
```

### 10.6 Signature Validation

Reject:

- Missing signature header.
- Missing timestamp.
- Missing v1 signature.
- Invalid timestamp format.
- Invalid hexadecimal signature.
- Incorrect signature length.
- Ambiguous duplicate signature fields.
- Timestamp outside the approved tolerance.
- Signature mismatch.

Proposed timestamp tolerance: 300 seconds.

Allow a bounded clock difference in either direction.

Signature comparison must use a constant-time comparison mechanism.

### 10.7 Payment Processing

A successful payment requires:

- Valid signature.
- Supported event type.
- Valid external event identifier.
- Existing order.
- Exact monetary amount match.
- Compatible current payment state.
- Durable idempotent processing.

A verified payment changes payment_status to PAID.

It does not automatically change the order lifecycle to ACCEPTED.

Response: 200 OK.

```json
{
  "event_id": "payment-event-001",
  "order_id": "order-uuid",
  "status": "PROCESSED",
  "payment_status": "PAID",
  "duplicate": false
}
```

### 10.8 Duplicate Payment Event

Response: 200 OK.

```json
{
  "event_id": "payment-event-001",
  "order_id": "order-uuid",
  "status": "PROCESSED",
  "payment_status": "PAID",
  "duplicate": true
}
```

A duplicate equivalent event must not:

- Create another payment record.
- Increment revenue again.
- Trigger another order transition.
- Produce duplicate business side effects.

A reused event identifier with conflicting business content returns 409 PAYMENT_EVENT_CONFLICT.

### 10.9 Payment Edge Cases

| Situation | Expected behavior |
|---|---|
| Correct signed payment | Confirm payment |
| Duplicate equivalent event | Idempotent acknowledgment |
| Incorrect amount | 409 PAYMENT_AMOUNT_MISMATCH |
| Invalid signature | 401 |
| Expired timestamp | 401 |
| Unknown order | 404 |
| Unsupported event type | Verified, safely ignored |
| Second successful event for paid order | No duplicate payment |
| Payment arrives after cancellation | Follow late-payment policy; never reopen order |
| Temporary database failure | 503, eligible for retry |

A late payment must remain observable for reconciliation.

Do not claim that refunds were executed unless a real refund integration exists.

The payment webhook is an evaluation-compatible confirmation interface, not a complete payment gateway integration.

---

## 11. Real-Time Tracking — Mandatory

### 11.1 Endpoint

    GET /api/orders/{id}/track

Transport: Server-Sent Events.

Required headers:

    Authorization: Bearer <token>
    Accept: text/event-stream

Response headers:

    Content-Type: text/event-stream
    Cache-Control: no-cache, no-transform

Disable intermediary buffering where supported.

Do not set HTTP/1.1-specific connection headers indiscriminately when using HTTP/2.

### 11.2 Authorization

Tracking is available to:

- Customer owning the order.
- Authorized restaurant.
- Currently assigned rider.
- Authorized administrator.

Resource authorization must complete before establishing the stream.

Unauthorized clients must receive a normal JSON error response before streaming begins.

### 11.3 Event Types

| Event | Responsibility |
|---|---|
| snapshot | Initial authoritative tracking state |
| order_status | Order lifecycle change |
| rider_assigned | Assignment information |
| rider_location | Latest permitted rider coordinates |
| eta_updated | Updated delivery estimate |
| rider_offline | Location freshness expired |
| payment_updated | Payment confirmation |
| heartbeat | Connection liveness |
| stream_error | Recoverable stream-level failure |

Every event must contain valid JSON data.

The client must tolerate unknown event types.

### 11.4 Initial Snapshot

Immediately after connection:

```text
id: snapshot-event-uuid
event: snapshot
data: {"order_id":"order-uuid","status":"ACCEPTED","payment_status":"PAID","rider_id":null,"rider_location":null,"eta_minutes":null,"order_version":2,"timestamp":"2026-12-22T10:35:00Z"}

```

Expanded JSON representation:

```json
{
  "order_id": "order-uuid",
  "status": "ACCEPTED",
  "payment_status": "PAID",
  "rider_id": null,
  "rider_location": null,
  "eta_minutes": null,
  "estimated_arrival_at": null,
  "order_version": 2,
  "timestamp": "2026-12-22T10:35:00Z"
}
```

### 11.5 Order Status Event

```text
event: order_status
data: {"order_id":"order-uuid","status":"READY","order_version":3,"timestamp":"2026-12-22T10:42:00Z"}

```

### 11.6 Rider Assigned Event

```text
event: rider_assigned
data: {"order_id":"order-uuid","rider_id":"rider-uuid","assignment_id":"assignment-uuid","timestamp":"2026-12-22T10:35:12Z"}

```

### 11.7 Rider Location Event

```text
event: rider_location
data: {"order_id":"order-uuid","rider_id":"rider-uuid","lat":21.1465,"lng":79.0890,"online":true,"location_sequence":42,"timestamp":"2026-12-22T10:35:15Z"}

```

Location events must be associated with the correct active assignment.

A location update must not expose another customer's order details.

### 11.8 ETA Event

```text
event: eta_updated
data: {"order_id":"order-uuid","eta_minutes":12,"estimated_arrival_at":"2026-12-22T10:47:00Z","method":"HAVERSINE_ESTIMATE","availability":"AVAILABLE","timestamp":"2026-12-22T10:35:00Z"}

```

ETA availability values:

- AVAILABLE
- PROVISIONAL
- STALE
- UNAVAILABLE

When an estimate cannot be calculated, use null rather than a fabricated value.

### 11.9 Rider Offline Event

```text
event: rider_offline
data: {"order_id":"order-uuid","rider_id":"rider-uuid","online":false,"last_seen_at":"2026-12-22T10:35:00Z","timestamp":"2026-12-22T10:36:00Z"}

```

An offline rider event does not automatically cancel an existing assignment.

### 11.10 Heartbeat Event

```text
event: heartbeat
data: {"timestamp":"2026-12-22T10:35:15Z"}

```

Proposed heartbeat interval: 15 seconds.

Heartbeats must not trigger unnecessary database queries.

### 11.11 Reconnection Behavior

```mermaid
sequenceDiagram
    participant C as Tracking Client
    participant S as SSE Service
    participant D as Authoritative State

    C->>S: Connect with bearer token
    S->>D: Retrieve current snapshot
    S-->>C: Initial snapshot
    S-->>C: Live updates
    Note over C,S: Connection interrupted
    C->>C: Bounded reconnect backoff
    C->>S: Reconnect
    S->>D: Retrieve latest snapshot
    S-->>C: Current authoritative state
    S-->>C: Subsequent updates
```

The initial implementation uses snapshot-based recovery.

Do not promise durable replay of every missed event.

Clients may send Last-Event-ID, but the server must document whether replay is supported.

Frontend must reconcile state using order versions and location ordering metadata.

### 11.12 Terminal Orders

When an order becomes DELIVERED or CANCELLED:

- Deliver the terminal state to authorized subscribers.
- Stop publishing unnecessary rider updates.
- Clean up the associated subscription.
- Prevent automatic reconnect loops for terminal orders.

A new tracking connection for a terminal order may return a final snapshot and close.

### 11.13 Stream Errors

Before stream initialization, use ordinary HTTP errors.

After initialization, HTTP status cannot be changed.

A recoverable stream failure may be represented as:

```text
event: stream_error
data: {"code":"TRACKING_UNAVAILABLE","message":"Tracking is temporarily unavailable.","retryable":true}

```

Do not emit stack traces or internal infrastructure details.

---

## 12. Evaluation Actor Generation — Mandatory

### 12.1 Endpoint

    POST /api/eval/actors

Authentication: Controlled evaluation endpoint.

This endpoint must exist in the deployed evaluation application when evaluation mode is enabled.

Proposed configuration:

    EVAL_ENABLED=true

When disabled, return 404 or do not register the endpoint.

Do not expose evaluator actor generation in an ordinary production environment.

### 12.2 Mandatory Request

```json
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
```

Field names must remain exactly compatible.

### 12.3 Validation

| Field | Requirement |
|---|---|
| riders | Non-negative integer |
| restaurants | Non-negative integer |
| customers | Non-negative integer |
| near.lat | Valid latitude |
| near.lng | Valid longitude |
| rider_capacity | Positive integer |

Proposed actor generation limit: 1,000 total actors per request.

Limits must accommodate mandatory evaluation workloads.

Do not introduce a limit that prevents the evaluator from creating its required actors.

### 12.4 Mandatory Response

Response: 200 OK.

```json
{
  "riders": [
    {
      "id": "rider-uuid",
      "token": "signed-rider-jwt",
      "capacity": 2
    }
  ],
  "restaurants": [
    {
      "id": "restaurant-uuid",
      "token": "signed-restaurant-jwt"
    }
  ],
  "customers": [
    {
      "id": "customer-uuid",
      "token": "signed-customer-jwt"
    }
  ]
}
```

The following names must remain unchanged:

- riders
- restaurants
- customers
- id
- token
- capacity

Do not rename token to access_token in this endpoint.

Do not wrap the response inside a data field.

### 12.5 Actor Provisioning Rules

- Create actual persisted users and corresponding actor profiles.
- Generate unique identities.
- Issue valid JWTs through the normal authentication infrastructure.
- Ensure token roles match actor types.
- Return actor identifiers rather than unrelated user identifiers.
- Use the requested rider capacity.
- Generate restaurant locations near the supplied coordinates.
- Initialize riders as available, with a fresh location at the supplied `near` coordinates (owner-approved policy). Normal location freshness, capacity and authorization checks still apply; provisioning does not keep a rider online indefinitely.
- Ensure generated actors can immediately access their permitted APIs.
- Do not create fake identifiers or placeholder tokens.
- Do not delete existing actors or orders during generation.

Generated tokens must remain valid for the complete evaluation workload.

Repeated actor-generation requests create independent actor sets unless an approved idempotency policy states otherwise.

### 12.6 Evaluation Isolation

Evaluation mode must not:

- Disable ordinary authorization checks.
- Bypass payment signature verification.
- Bypass capacity constraints.
- Skip order transition validation.
- Replace real asynchronous dispatch.
- Fabricate assignment or tracking results.
- Replace real AI integration with hardcoded answers.

Evaluation hooks exist to provision test actors, not to bypass application correctness.

---

## 13. AI Support API — Mandatory

### 13.1 Endpoint

    POST /api/support/ask

Authentication: Required.

Proposed request:

```json
{
  "order_id": "order-uuid",
  "question": "Where is my order and why is it taking so long?"
}
```

For operational questions, authorized administrators may omit order_id:

```json
{
  "question": "Which active orders are delayed and what are the main reasons?"
}
```

The original evaluator payload takes precedence if it defines a different mandatory request structure.

### 13.2 Validation

| Field | Requirement |
|---|---|
| question | Required, non-blank, maximum 2,000 characters |
| order_id | Valid UUID when provided |

An explicit order_id does not grant access to the order.

If a customer asks an order-specific question without an identifier, the service may resolve a single unambiguous active order.

Otherwise request clarification rather than selecting an arbitrary order.

### 13.3 Successful Response

Response: 200 OK.

```json
{
  "answer": "Your order has been prepared and is waiting for rider pickup. The latest estimate is approximately 12 minutes.",
  "order_id": "order-uuid",
  "source": "AI_TOOL_CALLING",
  "facts": {
    "order_status": "READY",
    "payment_status": "PAID",
    "dispatch_status": "ASSIGNED",
    "eta_minutes": 12,
    "rider_online": true
  },
  "delay": {
    "is_delayed": true,
    "primary_reason": "PICKUP_DELAY",
    "secondary_reasons": [],
    "evaluated_at": "2026-12-22T10:45:00Z"
  },
  "tools_used": [
    "getOrderDetails",
    "getDispatchStatus",
    "getDeliveryEstimate",
    "getDelayClassification"
  ],
  "generated_at": "2026-12-22T10:45:00Z"
}
```

The response structure may omit irrelevant optional facts.

Do not fabricate values merely to populate every field.

### 13.4 AI Source Classification

| Value | Meaning |
|---|---|
| AI_TOOL_CALLING | Real model response grounded in executed tools |
| AI_GENERAL | Model response to a permitted general question |
| DETERMINISTIC_FALLBACK | Application-generated fallback |
| CLARIFICATION_REQUIRED | More information is required |

Order-specific factual answers must use actual application data.

Do not label static responses as AI_TOOL_CALLING.

### 13.5 Tool Execution Contract

| Tool | Input | Output |
|---|---|---|
| getOrderDetails | order_id | Authorized order state and timestamps |
| getPaymentStatus | order_id | Verified payment state |
| getDispatchStatus | order_id | Current dispatch state |
| getRiderTracking | order_id | Authorized latest rider location |
| getDeliveryEstimate | order_id | Deterministic ETA |
| getDelayClassification | order_id | Deterministic delay evidence |
| listDelayedOrders | Bounded filters | Admin-only delayed order summaries |

Tool inputs must be validated independently.

Every tool must enforce authorization.

Do not accept user_id or role values generated by the model as trusted security context.

tools_used must represent tools actually executed during the request.

### 13.6 Delay Classification Contract

Proposed categories:

- NONE
- PAYMENT_PENDING
- RESTAURANT_ACCEPTANCE_DELAY
- RESTAURANT_PREPARATION_DELAY
- NO_RIDER_AVAILABLE
- DISPATCH_DELAY
- OFFER_TIMEOUT
- PICKUP_DELAY
- RIDER_OFFLINE
- DELIVERY_DELAY
- INSUFFICIENT_DATA

Use the approved classification rules and thresholds from REQUIREMENTS.md.

Delay classifications must be deterministic.

The AI model explains the classification; it must not invent operational causes.

### 13.7 AI Failure Response

When the provider is unavailable, a deterministic fallback may return:

```json
{
  "answer": "AI support is temporarily unavailable. Your order is currently READY and waiting for pickup.",
  "order_id": "order-uuid",
  "source": "DETERMINISTIC_FALLBACK",
  "facts": {
    "order_status": "READY"
  },
  "tools_used": [],
  "generated_at": "2026-12-22T10:45:00Z"
}
```

If no reliable fallback is available, return:

    503 AI_SERVICE_UNAVAILABLE

Do not hide provider failures or invent successful model execution.

---

## 14. Administrative and Operational APIs

### 14.1 Operational Overview

    GET /api/admin/overview

Authentication: ADMIN.

Response:

```json
{
  "orders": {
    "total": 300,
    "active": 180,
    "delivered": 110,
    "cancelled": 10,
    "delayed": 15
  },
  "riders": {
    "total": 100,
    "online": 92,
    "available": 30,
    "active_assignments": 140,
    "total_capacity": 200
  },
  "dispatch": {
    "pending_jobs": 40,
    "pending_offers": 20,
    "expired_offers": 12
  },
  "payments": {
    "confirmed_orders": 280,
    "pending_orders": 20
  },
  "generated_at": "2026-12-22T10:45:00Z"
}
```

Values above are illustrative only.

Every operational metric must be calculated from actual application state.

### 14.2 Administrative Orders

    GET /api/admin/orders

Authentication: ADMIN.

Supports bounded filtering and pagination.

Return the standard order collection representation.

Do not implement a separate incompatible order schema for administrators.

### 14.3 Delayed Orders

    GET /api/admin/delays

Authentication: ADMIN.

Optional parameters:

- reason
- page
- size
- from
- to

Response:

```json
{
  "orders": [
    {
      "order_id": "order-uuid",
      "status": "READY",
      "primary_reason": "PICKUP_DELAY",
      "delay_minutes": 8,
      "rider_id": "rider-uuid",
      "evaluated_at": "2026-12-22T10:45:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "total_elements": 1,
  "total_pages": 1
}
```

Operational delay results must use the same deterministic classification service as AI support.

---

## 15. Health and Documentation

### 15.1 Application Health

    GET /actuator/health

Public response:

```json
{
  "status": "UP"
}
```

Do not expose database connection strings, credentials, environment variables or sensitive dependency details.

Liveness must distinguish application failure from temporary external dependency failure.

AI provider availability must not determine basic application liveness.

### 15.2 OpenAPI Documentation

Required public documentation:

    GET /docs

Configure SpringDoc so the required route works.

The documentation must include:

- All mandatory evaluator endpoints.
- Authentication scheme.
- Required headers.
- Request schemas.
- Response schemas.
- Example payloads.
- Error responses.
- Idempotency semantics.
- Webhook signing instructions.
- SSE event documentation.
- Evaluation-mode behavior.

Do not rely exclusively on generated method signatures.

Use meaningful endpoint descriptions and schema examples.

The deployed OpenAPI documentation must match the implemented API.

---

## 16. Cross-Cutting API Requirements

### 16.1 Request Correlation

Support an optional incoming correlation header:

    X-Request-ID: <request_identifier>

Generate a server identifier when absent or invalid.

Return the effective identifier in response headers.

Do not trust arbitrary unbounded client-supplied identifiers.

### 16.2 CORS

Allow only configured frontend origins.

Support required methods:

- GET
- POST
- PATCH
- OPTIONS

Allow required headers:

- Authorization
- Content-Type
- Idempotency-Key
- X-Request-ID
- Last-Event-ID

Expose required response headers:

- Location
- X-Request-ID
- Idempotency-Replayed
- Retry-After

Do not use unrestricted production CORS configuration.

### 16.3 Rate Limiting

Rate limiting is an optional enhancement unless required by the approved plan.

If implemented:

- Apply stricter limits to login and registration.
- Apply bounded limits to AI requests.
- Allow legitimate five-second rider location updates.
- Allow evaluation workload throughput.
- Do not globally throttle all evaluation actors as one identity.
- Return 429 and Retry-After when applicable.

Rate limiting must not compromise mandatory evaluation performance.

### 16.4 Request Size and Pagination

Apply bounded request sizes.

Proposed JSON request size limit: 256 KB.

Use endpoint-specific limits where required.

All potentially large collection endpoints must support bounded results.

Maximum ordinary page size: 100.

Mandatory evaluation response arrays are exempt from ordinary pagination when the evaluator contract requires the complete actor set.

### 16.5 Data Privacy

Never expose:

- Password hashes.
- JWT signing secrets.
- Webhook signing secrets.
- Database credentials.
- AI provider credentials.
- Unnecessary customer contact details.
- Unrelated rider locations.
- Internal stack traces.

Location access must remain scoped to authorized delivery operations.

### 16.6 API Compatibility

The following changes are considered breaking:

- Renaming mandatory endpoints.
- Changing HTTP methods.
- Removing required fields.
- Changing required field types.
- Replacing direct responses with envelopes.
- Introducing mandatory fields absent from the evaluator contract.
- Changing authentication requirements unexpectedly.
- Changing established business error semantics.

Additional optional response fields are generally permitted.

Frontend clients must tolerate additional response fields.

---

## 17. End-to-End Evaluator Workflow

```mermaid
sequenceDiagram
    participant E as Evaluator
    participant API as Acciora API
    participant DB as PostgreSQL
    participant W as Dispatch Worker
    participant R as Redis
    participant AI as AI Support

    E->>API: POST /api/eval/actors
    API-->>E: Actors and valid tokens

    E->>API: POST rider location
    API->>R: Store coordinates and freshness
    API-->>E: Location accepted

    E->>API: POST /api/orders + Idempotency-Key
    API->>DB: Persist order
    API-->>E: PLACED order

    E->>API: Signed payment webhook
    API->>DB: Confirm payment
    API-->>E: Payment processed

    E->>API: POST order status ACCEPTED
    API->>DB: Persist status and dispatch event
    API-->>E: ACCEPTED order

    DB-->>W: Durable dispatch processing signal
    W->>R: Search nearby riders
    W->>DB: Persist rider offer

    E->>API: GET rider offers
    API-->>E: Pending offer

    E->>API: POST offer acceptance
    API->>DB: Atomic assignment and capacity update
    API-->>E: Assignment accepted

    E->>API: GET order tracking stream
    API-->>E: Initial tracking snapshot

    E->>API: POST order status READY
    E->>API: POST order status PICKED_UP
    E->>API: POST rider location
    API-->>E: SSE status and location events

    E->>API: POST /api/support/ask
    API->>AI: Authorized real-data tool calling
    AI-->>E: Grounded support response

    E->>API: POST order status DELIVERED
    API->>DB: Complete order and release capacity
    API-->>E: DELIVERED order
```

Every step must use real application behavior.

No endpoint may return fabricated success solely to satisfy the evaluation workflow.

---

## 18. Contract Verification and Change Control

Before considering an API requirement complete:

1. Implement contract-level tests.
2. Verify successful requests.
3. Verify invalid input handling.
4. Verify authentication and role restrictions.
5. Verify resource ownership.
6. Verify applicable concurrency and idempotency guarantees.
7. Verify actual response fields against this document.
8. Verify OpenAPI documentation.
9. Verify frontend or simulator integration where applicable.
10. Run the relevant regression tests.

Commit and push only after the complete requirement-level TDD cycle is verified.

Do not create separate commits for every minor test, DTO, controller adjustment or refactoring step.

Do not modify this contract merely to match an incorrect implementation.

Material contract changes require approval.

---

## 19. Final API Directive

The Acciora API must remain predictable, secure, evaluator-compatible, and independently testable.

The mandatory evaluator contract is a non-negotiable integration boundary.

Authentication must not replace resource authorization.

Idempotency must survive concurrent requests and application restarts.

Payment confirmation must depend on valid signatures and durable state.

Offer acceptance must preserve assignment uniqueness and rider capacity.

Tracking must expose actual order and rider state.

AI support must use real application tools and factual operational information.

All externally visible behavior must be supported by automated verification.
