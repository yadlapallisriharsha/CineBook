# How payments work

## The flow in this project (demo mode, no real money)

```
 User picks seats                      Server                                   DB
 ───────────────                       ──────                                   ──
 POST /api/reservations ─────────────▶ validate, check seats are free ───────▶ reservation (PENDING, expires in 5 min)
 { showtimeId, seatIds }               seats held via UNIQUE(showtime, seat)    + reservation_seats rows
                      ◀───────────── 201 reservation + expiresAt

 POST /api/reservations/{id}/pay ────▶ owner? still PENDING? not expired?
 { method: "UPI" }                     PaymentGateway.charge(amount) ──────────▶ payment (SUCCESS, providerRef)
                      ◀───────────── 200 CONFIRMED                              reservation -> CONFIRMED

 (user does nothing for 5 minutes)     ReservationExpiryJob (every 30 s) ──────▶ reservation -> EXPIRED, seat rows deleted
 DELETE /api/reservations/{id} ──────▶ PENDING: release seats
                                       CONFIRMED + upcoming: refund + free seats ▶ payment -> REFUNDED, reservation -> CANCELLED
```

Why a **hold** step? Payment takes time. Holding the seats (PENDING) means nobody else can book them while you
pay, and the hold expires automatically so abandoned carts never block seats forever.

Reports (capacity, seats sold, revenue) count **only CONFIRMED** reservations.

`PaymentGateway` is an interface. `MockPaymentGateway` always succeeds (choose "Test: decline" in the UI, method
`FAIL`, to simulate a declined card -> HTTP 402, reservation stays PENDING so the user can retry).

## Going live with a real gateway (Razorpay / Stripe)

Never let the browser tell the server "payment succeeded". The server must verify with the provider.

1. **Create order (server)** - `POST /api/reservations/{id}/pay-intent`: call the provider's API
   (Razorpay `orders.create` / Stripe `PaymentIntent`) with the amount from *your DB* (never from the client).
   Store the provider order id on the reservation. Return the order id to React.
2. **Pay (browser)** - React opens the provider's checkout widget (Razorpay Checkout / Stripe Elements) with that
   order id. Card/UPI details go straight to the provider and never touch your server (keeps you out of PCI scope).
3. **Confirm (server)** - two ways, use both:
   - the browser sends the provider's payment id + signature to your API, and you verify the HMAC signature;
   - the provider calls your **webhook** (`payment.captured` / `payment_intent.succeeded`); verify the webhook
     signature, then mark the reservation CONFIRMED and store the payment.
   The webhook is the source of truth: the user may close the tab right after paying.
4. **Idempotency** - webhooks can arrive twice. Confirming an already CONFIRMED reservation must be a no-op.
5. **Refunds** - `PaymentGateway.refund(providerRef, amount)` calls the provider's refund API.
6. **Edge case** - payment succeeds after the 5-minute hold expired and the seats were taken: auto-refund and tell the user.
   Mitigation: make the hold slightly longer than the provider's checkout timeout.

In code: add `RazorpayGateway implements PaymentGateway` (use the official SDK), remove `@Component` from
`MockPaymentGateway` (or use `@Profile("dev")`), put keys in environment variables (`RAZORPAY_KEY_ID`,
`RAZORPAY_KEY_SECRET`) - never in Git.
