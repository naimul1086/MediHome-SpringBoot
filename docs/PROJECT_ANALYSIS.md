# MediHome Project Analysis (Flask → Java Spring Boot)

## 1. Repository Inspection Summary

- **Source Repository**: `https://github.com/naimul1086/MediHome`
- **Original Runtime & Framework**: Python 3 / Flask (`app.py`, 3,817 lines) with Flask-SocketIO, Jinja2 HTML templates, `mysql-connector-python`, `werkzeug.security`, and Python `smtplib`.
- **Original Structure**:
  - `app.py`: Monolithic Flask entrypoint containing DDL schema creation (`tables_sql`), seed data, email helpers, auth/role decorators, all customer/storefront routes, all admin CRUD/report routes, and Socket.IO handlers.
  - `templates/`: 20 Jinja2 HTML templates (`index.html`, `login.html`, `signup.html`, `verify.html`, `medicines.html`, `view-details.html`, `cart.html`, `checkout.html`, `order-confirmation.html`, `invoice.html`, `dashboard.html`, `upload-prescription.html`, `review.html`, `about.html`, `contact.html`, `services.html`, `coming-soon.html`, `customer.html`, `admin-dashboard.html`, `admin_chat.html`).
  - `static/css/`: 15 page-specific CSS stylesheets.
  - `static/js/`: 15 page-specific JavaScript files.
  - `static/images/`: 11 image assets (`admin.jpg`, `cevit.jpeg`, `defaultMed.png`, `defaultUser.png`, `ecospirin.jpeg`, `favicon.ico`, `logo.png`, `logo2.png`, `napa.webp`, `paracetamol.webp`, `seclo.webp`).

## 2. Core Architectural Findings

1. **Authentication & Verification**:
   - Email + password signup generates a 6-digit verification code (`code_expiry` = +10 minutes) and sends an HTML email via SMTP.
   - Users must have `is_verified = 1` before login is permitted.
   - Roles are `customer` (default) and `admin`.
   - *Security Remediation During Migration*: Original `app.py` used Werkzeug PBKDF2 hashing on `/signup` and `/login`, while `/change_password` and `/admin/users/add` contained plaintext password handling, and `app.py` had hardcoded `secret_key`, DB credentials, and SMTP credentials. The Spring Boot migration enforces `BCryptPasswordEncoder` consistently across all password operations and moves all secrets to environment variables.
2. **Database Design Quirks Preserved**:
   - The original schema maintains three order tables (`orders`, `all_orders`, `dborders`) written in parallel during checkout, prescription order creation, and admin order CRUD, with `all_orders` powering admin views/reports and `dborders` powering customer dashboard/invoices. All 13 tables and synchronized order writes are preserved in PostgreSQL + Flyway to ensure zero behavioral drift.
   - `chat_messages` uses `sender_id = 0` to represent Admin and `receiver = 'admin'` (stored as string) when customers send to admin, or customer user ID as string when admin sends to a customer.
3. **Catalog, Cart & Checkout Rules**:
   - Medicines support search by name, case-insensitive category filtering, price range buckets (`under100`, `100to300`, `300to500`, `over500`), availability buckets (`in_stock` > 10, `low_stock` 1–10, `out_of_stock` 0), rating threshold (`>= min_rating`), and 12-per-page pagination.
   - Cart enforces stock bounds, calculates `delivery_fee = 50.00` and `tax = 10%` on the cart view, while checkout computes `inside_dhaka` (`'dhaka'` in address -> 70.00 standard / 100.00 fast / 150.00 sameday; outside -> 120.00 standard / 150.00 fast), `tax = 5%`, and promo codes (`percentage`, `fixed`, `free_delivery`) with per-user single-use enforcement via `user_promo_codes`.
   - Placing an order decrements `medicines.stock_quantity`, increments `medicines.sold_quantity`, records promo usage, clears cart when `source == 'cart'`, sends confirmation email, and renders confirmation + printable invoice (`number_to_words` formatted as `X.XX Taka Only`).
4. **Real-Time Live Chat**:
   - Flask-SocketIO used rooms `admin_room` and `user_{id}` with `join`, `send_message`, and `receive_message` events, backed by `chat_messages` persistence and `/admin/chat/customers` + `/admin/chat/messages/{customerId}` REST endpoints.
   - Migrated to Spring WebSocket + STOMP over `/ws` (with SockJS fallback) using `/app/chat.send`, `/topic/admin`, and `/topic/user.{userId}` (plus user-targeted messaging and JWT/session authorization).
5. **Frontend Independence**:
   - All 20 pages are decoupled from server-side Jinja2 templates into independent HTML5 + CSS3 + Vanilla JavaScript pages communicating exclusively via a centralized `frontend/js/api.js` REST & WebSocket client against `/api/*` and `/ws`.

## 3. Target Architecture

- **Backend (`backend/`)**: Java 21, Spring Boot 3.4.x, Maven, Spring Web, Spring Security (stateless JWT + role checks), Spring Data JPA / Hibernate, PostgreSQL + Flyway, Bean Validation, Spring Mail, Spring WebSocket (STOMP), OpenCSV/CSV export, JUnit 5 + Mockito + MockMvc.
- **Frontend (`frontend/`)**: Pure HTML5, CSS3, Vanilla JS preserving original layout, styles, and interactive behavior, backed by centralized `frontend/js/api.js`.
- **Database (`database/` & Flyway)**: PostgreSQL DDL & seed scripts (`V1__init_schema.sql`, `V2__seed_data.sql`) preserving all 13 tables, constraints, and all 88+ seeded medicines, 4 promo codes, and default settings.
