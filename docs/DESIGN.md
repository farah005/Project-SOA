# DESIGN.md — Product and UX Design
## Travel Reservation Platform

## 1. Product experience

The interface should feel like a clear travel-booking product, not an administration dashboard. The main customer journey is: discover → compare → quote → book → pay → track.

Use plain language, visible price breakdowns, clear availability messages and explicit booking states. Do not promise a booking until the backend confirms it.

## 2. Information architecture

### Public navigation
- Home
- Explore trips
- Destinations
- Sign in / Create account

### Authenticated customer navigation
- Search trips
- My bookings
- Profile / Account
- Help / FAQ
- Sign out

### Operator navigation
- Dashboard
- Flights
- Hotels / Rooms
- Bookings
- Operational issues
- Sign out

Operator pages must be hidden and protected for unauthorized users; hiding navigation is not a substitute for backend authorization.

## 3. Required screens

### 3.1 Home / Search
- Search form: destination, departure date, check-in/check-out dates, travelers.
- Search validation and helpful date constraints.
- Featured destinations/offers can use seeded demonstration data.
- Explain that availability and prices are confirmed during booking.

### 3.2 Search results
- Filters: destination, date, travelers, price range, hotel category and flight time where data exists.
- Sort: recommended, price ascending, duration.
- Offer card: destination, dates, hotel summary, flight summary, total indicative price, currency, availability timestamp.
- Loading skeleton, no-results state, provider-unavailable state and retry action.
- Pagination or progressive loading.

### 3.3 Offer details
- Hotel/room details and amenities.
- Flight route, schedule and baggage/conditions if available.
- Stay dates and traveler summary.
- Itemized estimated price.
- Cancellation conditions.
- CTA: “Continue to booking”.

### 3.4 Quote / Checkout
- Customer/traveler information required by the demo.
- Selected flight and room summary.
- Price breakdown: flight, hotel, extras, total and currency.
- Quote expiration notice.
- Payment account selection or safe demo payment method, depending on existing payment-service model.
- Explicit consent/confirmation before booking.
- Prevent duplicate submission while request is pending; send a stable idempotency key.

### 3.5 Booking processing
- Show progress in understandable terms: checking flight, reserving room, processing payment.
- Never show “confirmed” until API says `CONFIRMED`.
- If processing is asynchronous, poll booking status with backoff or use a supported update channel.
- If outcome is uncertain, say “We are verifying your reservation” rather than “Failed”.

### 3.6 Booking confirmation
- Booking reference.
- Confirmed flight and hotel.
- Payment result and amount.
- Dates, travelers and cancellation conditions.
- Link to “My bookings”.

### 3.7 My bookings / Booking details
- List upcoming, past and cancelled bookings.
- Status badge and readable explanation.
- Detail view with itinerary, amounts, reservation references and timestamps.
- Cancellation CTA only when allowed by backend policy.
- Clear message for cancellation pending or reconciliation required.

### 3.8 Operator dashboard
- Inventory summaries.
- Booking search and filters.
- Flight/room management.
- Booking detail and saga step status.
- Operational failure panel with safe error codes, not stack traces.
- All actions require role authorization and audit logging.

## 4. Design system guidance

- Responsive desktop-first layout that remains usable on mobile.
- Neutral background, strong readable typography and one primary accent color.
- Consistent spacing scale (4/8/12/16/24/32).
- Cards for travel offers; tables for operator inventory.
- Buttons: primary for main progression, secondary for alternatives, destructive for cancellation.
- Status colors must always be accompanied by text/icon; never rely on color alone.
- Use accessible labels, visible focus, keyboard navigation and sufficient contrast.
- Currency and dates must be formatted using locale-aware formatters. Store ISO date/time and currency codes in APIs.

## 5. Core interaction rules

- Search button disabled only while the same request is in progress.
- Checkout must prevent accidental double submit but still support safe retry using the same idempotency key.
- Validation appears next to fields and in an accessible summary.
- A `409 Conflict` explains that availability or state changed and offers a fresh search/quote.
- A `503`/`504` explains that a provider is temporarily unavailable; do not imply no availability.
- A `202 Accepted` shows a pending state and refreshes booking status.
- Cancellation requires a confirmation step that displays the policy and potential refund outcome.
- Customer can only see their own bookings; backend enforces this.

## 6. Example customer journey

```mermaid
flowchart TD
  A[Home / Search] --> B[Search results]
  B --> C[Offer details]
  C --> D[Quote / Checkout]
  D --> E[Booking processing]
  E -->|All steps succeed| F[Booking confirmed]
  E -->|Known failure| G[Compensation / Failed]
  E -->|Unknown timeout| H[Verifying booking]
  H --> F
  H --> G
  F --> I[My bookings]
  I --> J[Booking details]
  J --> K[Request cancellation]
```

## 7. Content and microcopy examples

- Indicative price: “Estimated total — availability and final price are rechecked before confirmation.”
- Processing: “We’re securing your flight and hotel. Please don’t submit another booking.”
- Pending: “Your request is still being processed. We’ll update this booking when the result is confirmed.”
- Conflict: “This option is no longer available at the quoted price. Please refresh your search.”
- Provider outage: “We can’t reach one of our booking partners right now. Your booking has not been confirmed.”
- Reconciliation: “We’re checking the final status of one part of your booking. Please contact support before creating another booking.”

## 8. UX exclusions for MVP

Do not design complex loyalty, promo-code, multi-city, currency conversion or live-chat experiences until core booking, payment, failure and cancellation flows are reliable.
