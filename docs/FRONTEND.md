
# Acciora — Frontend Architecture and User Experience

## 1. Document Authority

This document governs frontend architecture, design standards, application navigation, components, state management, and backend integration.

Related documents:

| Document | Responsibility |
|---|---|
| AGENTS.md | Agent execution instructions |
| REQUIREMENTS.md | Business requirements |
| ARCHITECTURE.md | System architecture |
| API_CONTRACT.md | API requests and responses |
| ENGINEERING.md | Technology and coding standards |
| TESTING.md | Testing requirements |
| PLAN.md | Implementation priorities |

Do not redefine backend business rules in the frontend.

API_CONTRACT.md remains authoritative for all external interfaces.

---

## 2. Frontend Objectives

The frontend must:

- Demonstrate complete order lifecycle management.
- Provide role-specific interfaces.
- Display actual rider assignments.
- Support live order tracking.
- Display rider location and delivery estimates.
- Demonstrate asynchronous dispatch.
- Provide genuine AI-powered support.
- Present operational information to administrators.
- Support light and dark themes.
- Remain responsive and accessible.
- Integrate exclusively with actual backend functionality.

The frontend is a demonstration and operational interface for a backend-intensive application.

It is not intended to replicate every feature of a commercial food delivery platform.

---

## 3. Scope and Priorities

### 3.1 Mandatory Frontend Features

| Feature | Priority |
|---|---|
| Authentication | P0 |
| Role-based navigation | P0 |
| Customer order creation | P0 |
| Customer order history | P0 |
| Restaurant order management | P0 |
| Rider availability management | P0 |
| Rider location submission | P0 |
| Rider offer acceptance | P0 |
| Pickup and delivery actions | P0 |
| Real-time tracking | P0 |
| AI support interface | P0 |
| Administrative overview | P0 |
| Light and dark themes | P0 |
| Responsive layouts | P0 |
| Loading and error states | P0 |

### 3.2 Optional Enhancements

| Feature | Priority |
|---|---|
| Dispatch visualization | P1 |
| Operational charts | P1 |
| Advanced map interactions | P1 |
| Demo scenario controls | P1 |
| Notification center | P2 |
| Advanced filtering | P2 |

### 3.3 Explicit Exclusions

Do not implement unless approved:

- Shopping cart infrastructure.
- Restaurant menu management.
- Coupon systems.
- Customer reviews.
- Real payment gateway checkout.
- Wallets and loyalty programs.
- Social login.
- Multi-language support.
- Mobile native applications.
- Complex animation systems.
- Restaurant recommendation engines.
- Extensive marketing pages.

These features do not directly improve mandatory evaluation performance.

---

## 4. Technology Stack

Use the compatible versions established in ENGINEERING.md.

| Technology | Responsibility |
|---|---|
| React | UI rendering |
| TypeScript | Type safety |
| Vite | Development and production builds |
| Tailwind CSS | Styling |
| React Router | Client-side routing |
| TanStack Query | Server-state management |
| React Context | Authentication and theme |
| Leaflet | Geographic visualization |
| React Leaflet | React map integration |
| Lucide React | Consistent icons |
| Vitest | Unit and component testing |
| React Testing Library | UI behavior testing |
| Playwright | Browser integration testing |

Use native browser APIs where sufficient.

Avoid Redux unless application complexity demonstrates a genuine need.

Avoid adding Axios when a centralized fetch-based client satisfies the requirements.

---

## 5. Frontend Architecture

### 5.1 Directory Structure

```text
frontend/
├── public/
├── src/
│   ├── app/
│   │   ├── App.tsx
│   │   ├── router.tsx
│   │   └── providers.tsx
│   ├── features/
│   │   ├── auth/
│   │   ├── customer/
│   │   ├── restaurant/
│   │   ├── rider/
│   │   ├── orders/
│   │   ├── tracking/
│   │   ├── support/
│   │   └── admin/
│   ├── shared/
│   │   ├── api/
│   │   ├── components/
│   │   ├── hooks/
│   │   ├── layouts/
│   │   ├── types/
│   │   ├── utils/
│   │   └── config/
│   ├── styles/
│   └── main.tsx
├── tests/
│   └── e2e/
├── .env.example
├── package.json
├── package-lock.json
├── tsconfig.json
└── vite.config.ts
```

This is a target structure, not a requirement to create empty directories.

Create modules when implementation requires them.

### 5.2 Feature Module Structure

Example:

```text
features/orders/
├── api/
│   └── orderApi.ts
├── components/
│   ├── OrderCard.tsx
│   └── OrderStatusBadge.tsx
├── hooks/
│   └── useOrders.ts
├── pages/
│   └── OrdersPage.tsx
├── types/
│   └── order.types.ts
└── utils/
    └── orderPresentation.ts
```

Do not introduce additional layers for trivial features.

### 5.3 Dependency Direction

```mermaid
flowchart TD
    A[Application and Routes] --> B[Feature Pages]
    B --> C[Feature Components]
    B --> D[Feature Hooks]
    D --> E[Feature API Clients]
    E --> F[Shared HTTP Client]
    F --> G[Acciora Backend]
    C --> H[Shared UI Components]
    D --> I[Query Cache]
```

Rules:

- Shared components must not depend on specific features.
- Feature components must not directly perform unrelated API operations.
- API clients must not contain presentation logic.
- Pages coordinate components and user workflows.
- Avoid circular imports.
- Keep reusable functionality within the appropriate ownership boundary.

---

## 6. Design System

### 6.1 Product Identity

Application name: Acciora.

Product positioning:

    Real-time food delivery orchestration platform.

Design direction:

- Professional.
- Minimal.
- Operationally focused.
- Clean typography.
- High information clarity.
- Restrained use of accent colors.
- Consistent spacing and interaction patterns.

Avoid copying the branding of existing food delivery companies.

### 6.2 Theme Tokens

Use semantic CSS variables instead of hardcoding colors throughout components.

| Token | Light theme | Dark theme |
|---|---|---|
| Background | #F8FAFC | #0B1120 |
| Surface | #FFFFFF | #111827 |
| Elevated surface | #F1F5F9 | #1E293B |
| Primary text | #0F172A | #F1F5F9 |
| Secondary text | #475569 | #94A3B8 |
| Border | #E2E8F0 | #334155 |
| Primary accent | #0F766E | #2DD4BF |
| Primary hover | #115E59 | #5EEAD4 |
| Success | #15803D | #4ADE80 |
| Warning | #B45309 | #FBBF24 |
| Error | #B91C1C | #F87171 |
| Information | #1D4ED8 | #60A5FA |

Colors are proposed implementation defaults.

Verify contrast before finalizing components.

Do not communicate critical information through color alone.

### 6.3 Typography

Use a system font stack or Inter when bundled appropriately.

| Element | Recommended size |
|---|---|
| Page title | 24–30px |
| Section heading | 18–20px |
| Card heading | 14–16px |
| Body text | 14–16px |
| Supporting text | 12–14px |
| Dashboard metric | 24–32px |

Avoid excessive font weights and oversized decorative headings.

### 6.4 Spacing and Shape

Use a consistent spacing scale:

    4, 8, 12, 16, 24, 32, 48 pixels

Recommended:

- Card radius: 12px.
- Input radius: 8px.
- Button radius: 8px.
- Ordinary page padding: 16–24px.
- Desktop sidebar width: approximately 240px.

Use subtle borders instead of heavy shadows.

### 6.5 Theme Behavior

- Support light and dark modes.
- Default to the operating system preference.
- Allow explicit user override.
- Persist theme preference in localStorage.
- Apply theme before initial rendering where practical.
- Do not store authentication secrets with theme preferences.

Map styling may use a different compatible tile presentation in dark mode.

Do not invert map tiles using arbitrary CSS filters if readability suffers.

---

## 7. Shared Application Layout

### 7.1 Authenticated Layout

```text
┌───────────────────────────────────────────────────────┐
│ Acciora        Connection Status      Theme   Profile │
├──────────────┬────────────────────────────────────────┤
│ Navigation   │ Page Title                             │
│              │ Supporting Description                 │
│ Overview     │                                        │
│ Orders       │ Main Content                           │
│ Tracking     │                                        │
│ Support      │ Cards / Tables / Maps                  │
│              │                                        │
│ Logout       │                                        │
└──────────────┴────────────────────────────────────────┘
```

Navigation items depend on the authenticated role.

Do not display inaccessible navigation destinations.

### 7.2 Mobile Layout

- Collapse the sidebar into a navigation drawer.
- Stack dashboard cards vertically.
- Allow tables to scroll horizontally where necessary.
- Keep primary actions visible.
- Avoid fixed layouts that obscure content.
- Ensure tracking maps remain usable on small screens.

### 7.3 Shared Components

Implement reusable components only when needed:

- Button.
- Input.
- Select.
- Dialog.
- Card.
- StatusBadge.
- LoadingSkeleton.
- EmptyState.
- ErrorState.
- Pagination.
- DataTable.
- MetricCard.
- ThemeToggle.
- ConnectionIndicator.
- ConfirmDialog.
- ProtectedRoute.
- RoleGuard.

Avoid constructing an extensive design-system library before feature development.

---

## 8. Routing and Navigation

### 8.1 Public Routes

| Route | Purpose |
|---|---|
| / | Application entry |
| /login | Authentication |
| /register | Customer registration |
| /unauthorized | Insufficient permission |
| * | Not found |

The root route may redirect authenticated users to their role dashboard.

Keep the unauthenticated landing page minimal.

### 8.2 Customer Routes

| Route | Purpose |
|---|---|
| /customer | Customer dashboard |
| /customer/restaurants | Restaurant discovery |
| /customer/orders/new | Create order |
| /customer/orders | Order history |
| /customer/orders/:id | Order details |
| /customer/orders/:id/track | Live tracking |
| /customer/support | AI support |

### 8.3 Restaurant Routes

| Route | Purpose |
|---|---|
| /restaurant | Restaurant dashboard |
| /restaurant/orders | Incoming and active orders |
| /restaurant/orders/:id | Order details |

### 8.4 Rider Routes

| Route | Purpose |
|---|---|
| /rider | Rider dashboard |
| /rider/offers | Pending offers |
| /rider/assignments | Active assignments |
| /rider/assignments/:id | Delivery workflow |

### 8.5 Administrator Routes

| Route | Purpose |
|---|---|
| /admin | Operational overview |
| /admin/orders | Operational order management |
| /admin/delays | Delayed order analysis |
| /admin/support | AI operational support |

### 8.6 Route Security

Frontend route guards improve usability.

They are not a security boundary.

The backend must independently authorize every request.

Unauthorized users must not receive protected data merely because a route is hidden.

---

## 9. Authentication Interface

### 9.1 Login Page

Required fields:

- Email.
- Password.

Required behavior:

- Validate required inputs.
- Display loading state.
- Prevent duplicate submissions.
- Display generic authentication errors.
- Store successful authentication in memory.
- Redirect according to authenticated role.

Do not provide a role selector that overrides backend-issued identity.

### 9.2 Registration Page

Public registration supports customers.

Required fields follow API_CONTRACT.md.

Do not expose unrestricted registration for administrators, restaurants, or riders.

Demo accounts may be provisioned through approved backend workflows.

### 9.3 Session Management

Use an AuthContext containing:

- Access token.
- Authenticated user.
- Actor identifier.
- Role.
- Authentication state.
- Login operation.
- Logout operation.

On HTTP 401:

- Clear expired authentication.
- Stop protected polling.
- Close SSE connections.
- Clear user-specific query caches.
- Redirect to login.

On HTTP 403:

- Display permission error.
- Do not automatically log out a valid user.

---

## 10. Customer Experience

### 10.1 Customer Dashboard

Display:

- Active order count.
- Recent orders.
- Current order status.
- Available restaurants.
- Quick access to tracking.
- Quick access to AI support.

Do not fabricate statistics.

### 10.2 Restaurant Discovery

Display actual backend restaurants.

Each restaurant card contains:

- Restaurant name.
- Address or location summary.
- Availability.
- Create order action.

Unavailable restaurants must not allow order creation.

Do not build a full menu catalog unless required by the approved backend scope.

### 10.3 Create Order

Required fields follow API_CONTRACT.md.

The initial demonstration may use:

- Restaurant selection.
- Declared order amount.
- Delivery coordinates.
- Delivery address.
- Optional item details.

Clearly distinguish demonstration order entry from a commercial shopping cart.

Coordinates may be entered manually or selected on a map.

### 10.4 Idempotent Submission

Generate an idempotency key when a logical order submission begins.

Rules:

- Reuse the same key when retrying the same request.
- Do not generate a new key after a network timeout.
- Generate a new key for a deliberately new order.
- Do not reuse a key with changed request content.
- Prevent accidental duplicate button submissions.

The backend remains responsible for durable idempotency.

### 10.5 Order History

Display:

- Order identifier.
- Restaurant.
- Total.
- Payment status.
- Order status.
- Creation time.
- Tracking action.

Support basic filtering by active, delivered, and cancelled orders.

Use server-side pagination.

### 10.6 Order Details

Display:

- Order lifecycle.
- Payment state.
- Assigned rider when available.
- Delivery information.
- Relevant timestamps.
- Tracking action.
- Cancellation action when permitted.

Do not independently decide whether a cancellation is legally valid.

Handle backend conflicts gracefully.

### 10.7 Payment Demonstration

Payment confirmation is performed through the signed backend webhook.

Do not expose the webhook secret to browser code.

Do not implement a browser-generated signed webhook.

For demonstrations, payment may be triggered through:

- The approved simulator.
- A local operator script.
- An explicitly approved server-side demonstration mechanism.

Clearly label simulated payments.

Never display a fake successful payment.

---

## 11. Restaurant Experience

### 11.1 Restaurant Dashboard

Display:

- Incoming orders.
- Accepted orders.
- Orders under preparation.
- Ready orders.
- Completed orders.

Use actual backend counts or clearly identified loaded-page counts.

### 11.2 Order Management

Group or filter orders by lifecycle status.

| Status | Available primary action |
|---|---|
| PLACED and unpaid | Await payment |
| PLACED and paid | Accept order |
| ACCEPTED | Mark ready |
| READY | Await rider pickup |
| PICKED_UP | View delivery progress |
| DELIVERED | View completed order |
| CANCELLED | View cancellation |

Only display actions permitted by the approved transition matrix.

The backend must validate all transitions again.

### 11.3 Interaction Behavior

- Disable action while its mutation is pending.
- Refresh affected queries after successful updates.
- Display conflict errors when order state changes externally.
- Do not optimistically display a completed business transition.
- Do not create fake rider assignments.

---

## 12. Rider Experience

### 12.1 Rider Dashboard

Display:

- Online or offline status.
- Availability preference.
- Total capacity.
- Active assignments.
- Remaining capacity.
- Latest location update.
- Pending offers.
- Current delivery tasks.

Online status and availability are separate concepts.

Do not treat an online rider as automatically available.

### 12.2 Location Submission

Support two modes:

1. Browser geolocation with explicit user permission.
2. Clearly labeled demonstration location simulation.

Submit updates every five seconds while location sharing is active.

Rules:

- Do not request location permission unnecessarily.
- Do not silently track location after logout.
- Stop updates when the component or session is terminated.
- Prevent overlapping location requests.
- Display failed location submissions.
- Distinguish simulated coordinates from actual device coordinates.

Browser geolocation requires HTTPS in deployed environments.

### 12.3 Offer Interface

Each offer displays:

- Order identifier.
- Restaurant or pickup location.
- Distance when available.
- Expiration countdown.
- Accept action.

Countdown must derive from the server-provided expiration timestamp.

Do not start a fresh 30-second countdown when an offer first appears in the browser.

### 12.4 Offer Polling

Use bounded polling while the rider is authenticated and relevant screens are active.

Proposed interval: two seconds.

Stop unnecessary polling after logout.

Expired offers should disappear or become disabled.

The backend remains authoritative for expiration.

### 12.5 Acceptance Handling

On successful acceptance:

- Refresh pending offers.
- Refresh active assignments.
- Refresh rider capacity.
- Display assignment confirmation.

On conflict:

- Display the backend-provided reason.
- Refresh affected state.
- Do not decrement or increment capacity locally.

### 12.6 Active Assignments

Each assignment displays:

- Order identifier.
- Pickup coordinates.
- Delivery coordinates.
- Current lifecycle status.
- Relevant actions.

Pickup is available only when the backend permits it.

Delivery is available only after valid pickup.

Multiple active assignments must remain independently manageable.

Do not assume every rider has capacity one.

---

## 13. Real-Time Tracking

### 13.1 Tracking Page Layout

```text
┌─────────────────────────────────────────────────┐
│ Order #ID              Live / Reconnecting     │
├────────────────────────────────┬────────────────┤
│                                │ Current Status │
│                                │ ETA            │
│          Tracking Map          │ Rider Status   │
│                                │ Last Updated   │
│                                │                │
├────────────────────────────────┴────────────────┤
│ PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED│
├─────────────────────────────────────────────────┤
│ Need help? Ask Acciora AI                       │
└─────────────────────────────────────────────────┘
```

On mobile, stack the status panel, map, and lifecycle timeline.

### 13.2 Map Requirements

Display when available:

- Restaurant marker.
- Customer delivery marker.
- Assigned rider marker.
- Latest rider location.
- Estimated delivery distance.

Use appropriate attribution for the selected map tile provider.

Do not claim straight-line map connections are actual road routes.

External routing APIs are not required for the initial implementation.

### 13.3 SSE Client

Native EventSource does not support arbitrary Authorization headers.

Use a compatible fetch-based SSE client or a verified library supporting bearer authentication.

Requirements:

- Send Authorization header.
- Parse streamed SSE events correctly.
- Handle partial chunks.
- Support cancellation through AbortController.
- Reconnect with bounded exponential backoff.
- Stop on authentication failure.
- Stop when tracking becomes terminal.
- Handle unknown event types safely.

Do not put JWTs in query parameters.

### 13.4 Tracking State

Maintain:

- Current order status.
- Order version.
- Payment status.
- Assigned rider.
- Latest rider coordinates.
- Location sequence.
- ETA.
- Last update timestamp.
- Connection state.

The initial snapshot establishes authoritative state.

Subsequent events update only their relevant fields.

Ignore stale order versions and stale location sequences.

Reset rider-specific location state when assignment identity changes.

### 13.5 Connection States

| State | UI behavior |
|---|---|
| Connecting | Display loading indicator |
| Connected | Display live indicator |
| Reconnecting | Preserve last known state |
| Disconnected | Display stale-data warning |
| Unauthorized | Require authentication |
| Completed | Stop reconnection |

Do not display disconnected information as live.

### 13.6 ETA Presentation

Display:

- Approximate remaining minutes.
- Estimated arrival time when available.
- Last update time.
- Unavailable or stale indication.

Label ETA as an estimate.

Do not invent values when the backend returns null.

---

## 14. AI Support Interface

### 14.1 Customer Support

Provide a compact conversational interface.

Suggested questions:

- Where is my order?
- Why is my order delayed?
- Has a rider been assigned?
- What is my estimated delivery time?
- Is my payment confirmed?

Allow custom questions.

Associate the request with an authorized order where applicable.

### 14.2 Response Presentation

Display:

- AI-generated answer.
- Relevant factual order information.
- ETA when available.
- Delay reason when available.
- Response timestamp.

Clearly distinguish:

- AI tool-grounded response.
- General AI response.
- Deterministic fallback.
- Clarification request.

Do not present a deterministic fallback as a successful AI response.

### 14.3 Request Behavior

- Disable duplicate submission while processing.
- Display provider timeout or unavailable state.
- Allow retry.
- Preserve the current question after recoverable failure.
- Bound displayed conversation history.
- Render text safely.

Persistent conversation history is not mandatory.

### 14.4 Administrative AI Support

Provide operational questions such as:

- Which orders are delayed?
- Why are orders waiting for riders?
- Which riders are offline?
- What is causing dispatch backlog?

Display only information returned through authorized backend tools.

Do not independently generate operational conclusions in browser code.

---

## 15. Administrative Dashboard

### 15.1 Overview

Display actual backend metrics:

- Total orders.
- Active orders.
- Delivered orders.
- Cancelled orders.
- Delayed orders.
- Online riders.
- Available riders.
- Active assignments.
- Total rider capacity.
- Pending dispatch jobs.
- Pending offers.
- Expired offers.

Use compact metric cards and clear labels.

### 15.2 Operational Orders

Display a paginated table containing:

- Order ID.
- Restaurant.
- Order status.
- Payment status.
- Assigned rider.
- Creation time.
- Delay classification when available.

Provide status filters and basic search where supported.

Do not implement client-side filtering over an incomplete server dataset.

### 15.3 Delay Analysis

Display:

- Delayed order identifier.
- Current lifecycle state.
- Primary delay reason.
- Delay duration.
- Rider availability information.
- Last evaluation timestamp.

Use the same backend classification returned to AI support.

### 15.4 Operational Charts

Optional charts may include:

- Orders by status.
- Rider capacity utilization.
- Delay reason distribution.
- Dispatch backlog.

Charts must use actual data.

Do not generate fictional historical trends.

Avoid adding a chart library unless the implemented dashboard requires it.

---

## 16. State Management

### 16.1 State Ownership

| State | Owner |
|---|---|
| Authentication | AuthContext |
| Theme | ThemeContext |
| Server resources | TanStack Query |
| Form values | Local component state |
| Tracking stream | Dedicated tracking hook |
| Map interaction | Local component state |
| Dialog visibility | Local component state |
| Route parameters | React Router |

Do not duplicate server resources in multiple global stores.

### 16.2 Query Keys

Use consistent hierarchical query keys.

Examples:

```typescript
["orders", actorId, filters]
["order", orderId]
["rider", riderId]
["rider", riderId, "offers"]
["rider", riderId, "assignments"]
["admin", "overview"]
["admin", "delays", filters]
```

Include relevant identity and filter information.

Clear protected query data on logout.

### 16.3 Mutations

Use mutations for:

- Order creation.
- Order status updates.
- Rider availability.
- Offer acceptance.
- AI support requests.

Invalidate only affected queries.

Do not globally refresh every cached resource after each operation.

### 16.4 Optimistic Updates

Avoid optimistic updates for:

- Payment confirmation.
- Offer acceptance.
- Capacity changes.
- Order lifecycle transitions.

These operations depend on authoritative transactional state.

Optimistic updates may be used for harmless presentation preferences.

---

## 17. API Integration

### 17.1 Shared HTTP Client

Provide one centralized HTTP client responsible for:

- Base URL configuration.
- Authorization header.
- JSON serialization.
- Response parsing.
- Structured error handling.
- Request cancellation.
- Request timeout.
- Correlation identifiers.

Do not duplicate fetch configuration across feature components.

### 17.2 Type Safety

Define explicit request and response types.

Do not use any as the default API response type.

Validate uncertain external data at appropriate boundaries.

Keep frontend types aligned with API_CONTRACT.md.

Generated OpenAPI types may be introduced if they simplify maintenance.

### 17.3 Retry Policy

Automatically retry only appropriate transient failures.

Do not automatically retry:

- Invalid credentials.
- Validation failures.
- Authorization failures.
- Business conflicts.
- Non-idempotent mutations without protection.

Order creation retries must preserve the original idempotency key.

### 17.4 Environment Configuration

Use:

    VITE_API_BASE_URL
    VITE_APP_NAME
    VITE_LOCATION_INTERVAL_MS

Never expose:

- Database credentials.
- JWT signing keys.
- AI provider keys.
- Payment webhook secrets.

---

## 18. Loading, Error and Empty States

Every data-driven page must support:

- Initial loading.
- Successful response.
- Empty result.
- Recoverable failure.
- Unauthorized access.
- Stale information where relevant.

Use skeletons for ordinary loading states.

Use clear error messages and retry actions.

Do not display empty tables while data is still loading.

Do not suppress backend failures to maintain visual appearance.

Business conflicts should explain the relevant reason without exposing internal details.

---

## 19. Accessibility and Responsiveness

### 19.1 Accessibility

- Use semantic HTML.
- Associate labels with form inputs.
- Provide keyboard-accessible controls.
- Maintain visible focus indicators.
- Provide accessible names for icon-only buttons.
- Use meaningful alternative text.
- Maintain sufficient text contrast.
- Announce important dynamic status changes.
- Support reduced-motion preferences.

Avoid excessive live-region announcements for five-second location updates.

### 19.2 Responsive Breakpoints

| Layout | Approximate width |
|---|---|
| Mobile | Below 640px |
| Tablet | 640–1023px |
| Desktop | 1024px and above |

Use content-driven layouts rather than rigid device-specific assumptions.

Critical workflows must remain usable at narrow mobile widths.

---

## 20. Frontend Performance

- Lazy-load heavy role-specific pages where useful.
- Load maps only when needed.
- Avoid unnecessary global state updates.
- Avoid rerendering entire dashboards for each location event.
- Use bounded polling.
- Cancel abandoned requests.
- Avoid large unoptimized assets.
- Avoid unnecessary animation libraries.
- Keep production bundle size reasonable.

Do not introduce memoization everywhere without evidence of a performance problem.

---

## 21. Frontend Testing

Follow TESTING.md for the complete scenario registry.

Minimum critical coverage:

- Authentication.
- Route guards.
- Role-specific navigation.
- Order creation.
- Idempotency-key preservation.
- Restaurant transitions.
- Rider location submission.
- Offer countdown.
- Offer acceptance conflicts.
- Capacity rendering.
- SSE parsing and reconnection.
- AI support and fallback.
- Theme switching.
- Logout cleanup.

Use actual backend integration for critical end-to-end workflows.

Do not rely exclusively on mocked API responses.

---

## 22. Implementation Sequence

Implement frontend functionality only when corresponding backend contracts are stable.

Recommended order:

1. Project initialization.
2. Shared theme and layout.
3. HTTP client.
4. Authentication.
5. Protected routing.
6. Customer order workflows.
7. Restaurant workflows.
8. Rider workflows.
9. Real-time tracking.
10. AI support.
11. Administrative dashboard.
12. Responsive refinement.
13. End-to-end verification.

Do not spend significant time on visual refinement before functional integration.

---

## 23. Frontend Definition of Done

A frontend requirement is complete when:

- It uses the actual approved API.
- Authentication and role behavior are correct.
- Loading, error, and empty states exist.
- Relevant component tests pass.
- Relevant integration workflows pass.
- TypeScript checks pass.
- ESLint passes.
- Production build succeeds.
- Light and dark themes remain usable.
- Responsive behavior is acceptable.
- No secrets are exposed.
- No fabricated business data is displayed.
- Requirement-level verification is recorded.

Commit and push only after the complete requirement passes its applicable TDD and quality gates.

---

## 24. Final Frontend Directive

Acciora's frontend must make backend capabilities visible and understandable.

Prioritize functional workflows, accurate operational information, and reliable real-time integration.

Keep the interface professional without introducing unnecessary design complexity.

The frontend must never bypass backend authorization, payment validation, dispatch constraints, or order lifecycle rules.

Every displayed operational value must originate from actual application state or be explicitly labeled as demonstration data.
