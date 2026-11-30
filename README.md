# PadelHub

A management system for a padel club, built as the final project of Computer Programming 2 (Java).
Members book courts and join clinics, coaches run lessons, the reception desk takes payments,
and the manager looks after prices, coach payouts and the audit log.

It is a REST API made with **Java 21 + Spring Boot 3**, an in-memory **H2** database, a **web UI** for members
and staff (plain HTML, CSS and JavaScript served by the same app) and **Swagger UI** to try every endpoint by hand.

**Repository:** <https://github.com/Lucianoaja/padelhub>

---

## 1. What you need

- **JDK 21** (check with `java -version`).
- Nothing else. Maven is not needed: the Maven Wrapper (`mvnw` / `mvnw.cmd`) downloads it the first time
  (that first run needs internet).

## 2. Run it

From the project folder:

```bash
# macOS / Linux
./mvnw spring-boot:run

# Windows PowerShell (in the old cmd.exe write it without the .\ )
.\mvnw.cmd spring-boot:run
```

Or build the executable JAR and run it (it works from any folder, nothing else is needed next to it):

```bash
./mvnw clean package          # Windows: .\mvnw.cmd clean package
java -jar target/padelhub.jar
```

Then open **the web UI: <http://localhost:8080>** and click one of the demo accounts.

| What | Where |
|---|---|
| Web UI (sign in, member app, club console) | <http://localhost:8080> |
| Swagger UI (try the API) | <http://localhost:8080/swagger-ui.html> |
| API description (JSON) | <http://localhost:8080/v3/api-docs> |
| H2 database console | <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:mem:padelhub`, user `sa`, no password) |

Stop the app with `Ctrl + C`. The database lives in memory, so **every start begins again with fresh demo data**.

## 3. Run the tests

```bash
./mvnw clean test             # Windows: .\mvnw.cmd clean test
```

- **71 unit tests** with JUnit 5 + Mockito, mostly on the service layer: slot locking, booking conflicts, prices
  and split payments, invoices and balances, cancellation fees, coach payouts, users, roles and sign-in, courts,
  plans, members and input validation.
- **28 integration tests** (bonus) that call the real endpoints with MockMvc and the demo data.
- **JaCoCo** checks that the `service` package has at least **70% line coverage** (it is at about 89%).
  If coverage drops below 70% the build fails. Report: `target/site/jacoco/index.html`.

## 4. How to call the API

Every request says **who is acting** with the header `X-Username`: this is how each role "logs in". Each service
then checks that user's role, so a member who sends `X-Username: member1` can only do what a member is allowed to do.
The web UI's sign-in page checks the password once (`POST /api/auth/login`) and then sends `X-Username` like any other
client. Real tokens and BCrypt passwords are the optional Spring Security phase 11.

```bash
curl -H "X-Username: member1" http://localhost:8080/api/me/invoices
```

In Swagger UI every endpoint has an `X-Username` field: type a username from the table below.
Plans, courts, the court timetable, coaches and open clinics are public and need no header.

### Demo logins

| Username | Password | Role | What they can do |
|---|---|---|---|
| `reception` | `reception123` | RECEPTIONIST | Register members, book / move / cancel for anyone, record payments, mark NO_SHOW |
| `coach1`, `coach2` | `coach123` | COACH | Create and move **their own** lessons, mark attendance, see their payouts |
| `member1` … `member6` | `member123` | MEMBER | Book courts within their plan, join clinics, see **only their own** reservations, invoices, notifications |
| `manager` | `manager123` | MANAGER | Court prices, plans, coach payouts, audit log, see any invoice |
| `admin` | `admin123` | ADMIN | Staff logins and roles, register coaches |

(The web UI's sign-in page checks these passwords. With the `X-Username` header alone only the username matters.)

### Demo data

Dates are relative to the day you start the app.

- 3 plans: **Basic** (no discount, 3 days ahead), **Standard** (5%, 7 days), **Premium** (10%, 14 days).
- 6 courts: Indoor 1–4, Outdoor 1, and Outdoor 2 **in maintenance**. 2 coaches, 6 members (`MEM-0001` … `MEM-0006`).
- **member1** (Lucia, Standard plan) has a court booking tomorrow at 18:30 split with member2–4,
  a private lesson with coach1 in 2 days (20.00 of 45.00 paid), a booking she cancelled late (14.25 fee)
  and a place in a group clinic in 3 days. Her outstanding balance is **59.25**.
- **coach1** taught a lesson 5 days ago that is completed and paid (ready for a payout);
  **coach2** taught one yesterday that still waits for attendance.
- A **busy week** for the dashboard: 33 court bookings by member2–member6 from 6 days ago to 7 days ahead, booked at
  reception. Finished ones are completed and paid; upcoming ones are paid only by the organiser. They never involve
  member1 or tomorrow, so the stories above stay the same.

## 5. A 5-minute tour

### In the web UI (<http://localhost:8080>)

1. Click **Lucia Fernandez** (member1). Home shows her balance (59.25), her plan and her next games.
2. **Book a court** → pick a day → click a free slot. The dialog holds the slot for 5 minutes and shows the price step
   by step. Add friends with their member codes (`MEM-0002`, `MEM-0003`…) and book: every player gets an invoice.
   Click a day with a lock (beyond her plan) to see the server refuse it.
3. **My games** → cancel that booking (free, more than 24 h ahead). **Wallet** shows invoices, payments and refunds.
4. Sign out and click **Rosa Delgado** (reception). **Schedule** shows every court: click a free slot to book for members.
   **Members** → open Lucia → record a payment. In any staff form, tick *Skip the browser checks* to see the server's
   own validation messages under the fields.
5. Sign out and click **Javier Molina** (manager): **Dashboard**, **Coach payouts** (Carlos Ruiz, 60% → 27.00) and the
   **Audit log**. **Carlos Ruiz** (coach) and **Admin** have their own pages too.

The UI hides what a role cannot do, but the server checks every request again: the UI is just another API client.

### In Swagger UI

| # | Try this | As |
|---|---|---|
| 1 | `GET /api/courts/1/slots?date=…` to see tomorrow's timetable (FREE, HELD, BOOKED, CLOSED) | anyone |
| 2 | `POST /api/bookings` with `courtId: 1`, a `startTime` **two days from today at 09:30** (e.g. `2026-12-01T09:30:00`) and `playerMemberIds: [1]` → 22.80 (24.00 minus her 5%) | `member1` |
| 3 | `GET /api/me/invoices` to see the new charge and the balance | `member1` |
| 4 | `POST /api/invoices/{id}/payments` with `{"amount": 22.80, "method": "CARD"}` | `reception` |
| 5 | `POST /api/reservations/{id}/cancel`: more than 24 h ahead, so it is free and the payment comes back as a refund | `member1` |
| 6 | `POST /api/lessons/4/players` with `{"memberId": 2}` to join the demo clinic | `member2` |
| 7 | `PATCH /api/reservations/6/attendance` with `{"status": "COMPLETED"}` | `coach2` |
| 8 | `POST /api/payouts` with `{"coachId": 1, "periodStart": "<30 days ago>", "periodEnd": "<today>", "ruleType": "PERCENTAGE", "rate": 60}` → 27.00 (`ruleType` can also be `HOURLY_FEE`, where `rate` is the fee per hour) | `manager` |
| 9 | `POST /api/notifications/reminders` runs the reminder job now and says how many players it reminded; they see it at `GET /api/me/notifications` (e.g. `member1` once tomorrow's 18:30 booking is less than 24 h away) | `reception` |
| 10 | `GET /api/audit-log` to see who changed what | `manager` |

Try a bad request too, for example booking the same slot again: every error comes back as the same JSON body.

```json
{ "timestamp": "...", "status": 409, "error": "Conflict",
  "message": "Court 'Indoor 1' already has a court booking ...", "path": "/api/bookings" }
```

## 6. The main rules

| Area | Rule |
|---|---|
| Slots | 90-minute slots from 08:00 to 23:00 (last start 21:30). Courts in maintenance or closed for weather cannot be booked. |
| Conflicts | A court can't be booked twice for the same time, and a coach can't teach two lessons at once (409). |
| Slot hold | A user can hold a slot for 5 minutes while booking; anyone else gets 409. Expired holds are free again. |
| Plan rules | Members can book only up to their plan's days ahead and monthly quota. Reception can book for them without limits. |
| Price | Court base price (outdoor is 20% cheaper) → **+25% from 18:00** → minus the plan discount of the member who books. Lessons cost the coach's hourly rate. |
| Split | The price is shared between the players and always adds up exactly: 10.00 / 3 = 3.34 + 3.33 + 3.33. |
| Invoices, payments, balance | Three separate things. Balance = total invoiced − total paid. Paying more than is owed → 400. |
| Cancellation | Free with 24 h notice, 50% later, 100% for a no-show. What was already paid is refunded and the fee is a separate invoice. A coach cancelling their own lesson is always free. |
| Coach payouts | A percentage of lesson revenue (0–100%) or a fee per hour. Only **completed and fully paid** lessons count. |
| Reminders | Every 10 minutes a job reminds each player of reservations starting within 24 h, **once**: in the app and with a mock email (a log line). |
| Audit log | Every change to a price, plan, payment, refund, fee or payout is saved with who, what, old → new and when. |

**Held slots are visible to everyone, read-only.** The timetable shows a held slot as `HELD` (with the time the hold
ends) instead of hiding it. Other users can see that it may be taken in a few minutes, but only the person holding it
can book it. We chose this so nobody plans around a slot that looks free but isn't.

## 7. How the code is organised

```
com.padelhub
├── controller    REST endpoints. Thin: find the acting user, call one service method, return a DTO
├── service       All business rules and role checks
├── repository    Spring Data JPA interfaces
├── model         JPA entities and enums (Court → Indoor/Outdoor, Reservation → CourtBooking/Lesson → ...)
├── dto           Request and response records with Bean Validation
├── exception     Custom exceptions (each knows its HTTP status) and the GlobalExceptionHandler
├── rule          Strategy classes: pricing, cancellation and commission rules
├── notification  NotificationSender: in-app and mock email
└── config        Demo data (DataLoader), the reminder scheduler, Swagger setup

src/main/resources/static     The web UI, served by Spring Boot
├── index.html                Sign-in page with demo accounts
├── member.html               Member app: home, book a court, my games, clinics, wallet
├── staff.html                Club console: dashboard, schedule, members, courts, plans, payouts, audit log, users
├── css/padelhub.css          One stylesheet for every page
└── js/                       api.js (the only file that calls the API), ui.js (shared helpers), one file per page
```

Endpoints added for the web UI: `POST /api/auth/login` (check a password, get the role),
`GET /api/members/by-code/{code}` (find a friend by member card, shows only code and name) and
`GET /api/bookings/quote?courtId=&startTime=` (the price of a slot for the acting member, before booking).

## 8. Team and contributions

Each member built one area end to end (model, repositories, services, controllers and tests); the Git history shows
who committed what.

| Member | GitHub | Area |
|---|---|---|
| Tomás Trujillo | [TomasTrujillo369](https://github.com/TomasTrujillo369) | Project setup, users and roles, members and membership plans, custom exceptions and the `GlobalExceptionHandler` |
| Luciano Aja | [Lucianoaja](https://github.com/Lucianoaja) | Courts, court bookings, availability timetable, conflict detection and slot locking (holds) |
| Alejandro | [Alepatzan](https://github.com/Alepatzan) | Pricing rules, invoices and payments, split payments, cancellation policy, audit log |
| Santiago Duran | [SantiagoDuran25](https://github.com/SantiagoDuran25) | Coaches, lessons and group clinics, coach payouts and commission rules, reminders and notifications, demo data, web UI |

## 9. Good to know

- The acting user comes from the `X-Username` header. The sign-in page checks the password, but the API trusts the
  header: real tokens are the optional phase 11.
- The web UI needs no internet and no build step: plain HTML, CSS and JavaScript modules inside the JAR.
- All data is in memory and is reset on every restart.
- The percentages of the rules (+25% peak, 50% late fee, ...) are constants in the classes of the `rule` package.
- Times use the computer's clock, so the demo data is always around "today".
