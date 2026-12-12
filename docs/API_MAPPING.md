# MediHome Flask → Spring Boot API Mapping

All REST endpoints are served under `/api` and return JSON (except CSV exports and binary file downloads). Authentication uses `Authorization: Bearer <jwt>` tokens (with `ROLE_CUSTOMER` and `ROLE_ADMIN`).

## 1. Authentication & Account Routes

| Flask Route | Methods | Spring Boot Endpoint | Auth | Notes |
|---|---|---|---|---|
| `/signup` | GET, POST | `POST /api/auth/signup` | Public | Validates matching passwords, hashes with BCrypt, generates 6-digit code (+10m expiry), sends email |
| `/verify` | GET, POST | `POST /api/auth/verify` | Public | Verifies 6-digit code & expiry, sets `is_verified = true` |
| `/login` | GET, POST | `POST /api/auth/login` | Public | Enforces `is_verified = true`, returns JWT + user profile + role |
| `/logout`, `/admin/logout` | GET | `POST /api/auth/logout` | Authenticated | Stateless token clear on client (+ server audit hook) |
| (session check) | GET | `GET /api/auth/me` | Authenticated | Returns current logged-in user + cart count |

## 2. Public Storefront & Catalog Routes

| Flask Route | Methods | Spring Boot Endpoint | Auth | Notes |
|---|---|---|---|---|
| `/` | GET | `GET /api/home` | Public | Top 4 medicines by `sold_quantity`, distinct categories, latest 3 reviews, site stats, settings |
| `/medicines`, `/medicines/<category>` | GET | `GET /api/medicines` | Public | Query params: `category`, `search`, `price_range`, `availability`, `rating`, `page`, `size=12` |
| `/medicine_details/<int:medicine_id>` | GET | `GET /api/medicines/{id}` | Public | Returns medicine + up to 4 recommended medicines (same category first, then random fill) |
| `/contact` | GET, POST | `POST /api/contact` | Public | Saves `contact_messages` entry |
| `/subscribe` | POST | `POST /api/newsletter/subscribe` | Public | Regex validates email, prevents duplicate subscription |
| `/uploads/**`, `/prescriptions/**` | GET | `GET /api/files/uploads/{filename}`, `GET /api/files/prescriptions/{filename}` | Public / Auth | Serves uploaded avatars, medicine images, and prescription files safely |

## 3. Cart & Checkout Routes

| Flask Route | Methods | Spring Boot Endpoint | Auth | Notes |
|---|---|---|---|---|
| `/cart` | GET | `GET /api/cart` | Customer/Admin | Cart items, subtotal, delivery_fee (`50.00`), tax (`10%`), total, 4 recommendations, 6 recently viewed |
| `/add_to_cart`, `/add_to_cart_from_recommendations` | POST | `POST /api/cart/items` | Customer/Admin | Checks medicine existence & stock; adds or increments quantity; returns updated `cartCount` |
| `/update_cart` (`increase`/`decrease`) | POST | `PUT /api/cart/items/{cartId}` | Customer/Admin | Body `{ "action": "increase" \| "decrease" }` or `{ "quantity": N }` |
| `/update_cart` (`remove`) | POST | `DELETE /api/cart/items/{cartId}` | Customer/Admin | Removes owned cart item |
| `/update_cart` (`clear`) | POST | `DELETE /api/cart` | Customer/Admin | Clears current user's cart |
| `/buy_now`, `/checkout`, `/checkout/<id>/<qty>` | GET, POST | `POST /api/checkout/preview` | Customer/Admin | Computes cart or buy-now items, Dhaka vs outside delivery options, 5% tax |
| `/checkout` (promo POST) | POST | `POST /api/checkout/promo` | Customer/Admin | Validates promo code eligibility & computes discount |
| `/place_order` | POST | `POST /api/orders` | Customer/Admin | Atomic transaction: creates records in `orders`, `all_orders`, `dborders`, updates medicine stock & sold count, records promo usage, clears cart, sends order email |
| `/order_confirmation/<order_ids>` | GET | `GET /api/orders/confirmation?orderIds=1,2` | Customer/Admin | Returns confirmation details for order IDs |
| `/invoice/<order_ids>` | GET | `GET /api/orders/invoice?orderIds=1,2` | Customer/Admin | Owner or Admin check; returns invoice totals, `amountInWords`, company info |

## 4. Customer Dashboard, Prescriptions & Reviews

| Flask Route | Methods | Spring Boot Endpoint | Auth | Notes |
|---|---|---|---|---|
| `/dashboard` | GET | `GET /api/dashboard` | Customer/Admin | Profile, recent 5 orders, all orders (+3d estimated delivery), prescriptions, stats, eligible review medicines |
| `/update_profile` | POST | `PUT /api/dashboard/profile` | Customer/Admin | Multipart form data (`profileName`, `profileEmail`, `profilePhone`, `profileAddress`, optional `profileImage`) |
| `/change_password` | POST | `PUT /api/dashboard/password` | Customer/Admin | Verifies current password with BCrypt, validates match, hashes new password |
| `/reorder_order/<int:order_id>` | GET, POST | `POST /api/dashboard/reorder/{orderId}` | Customer/Admin | Resolves medicine ID & quantity for checkout redirect |
| `/reorder_most_recent` | POST | `POST /api/dashboard/reorder/latest` | Customer/Admin | Resolves latest order's medicine ID & quantity for checkout redirect |
| `/upload_prescription`, `/handle_prescription_upload` | POST | `POST /api/prescriptions` | Customer/Admin | Multipart upload (`png/jpg/jpeg/gif/pdf`), saves prescription record |
| `/create_order_from_prescription` | POST | `POST /api/prescriptions/{id}/order` | Customer/Admin | Creates prescription order in `all_orders`, `orders`, `dborders` & marks prescription `Order Created` |
| `/submit_review` | GET, POST | `GET /api/reviews/eligible-medicines`, `POST /api/reviews` | Customer/Admin | Lists ordered medicines & submits 1–5 rating + quote |

## 5. Admin Panel Routes (`ROLE_ADMIN`)

| Flask Route | Methods | Spring Boot Endpoint | Notes |
|---|---|---|---|
| `/admin_dashboard` | GET | `GET /api/admin/dashboard` | KPIs (`totalSales`, `totalUsers`, `totalOrders`, `totalMedicines`), `recentActivity`, `newOrders` |
| `/admin/users` | GET | `GET /api/admin/users?page=1&size=10` | Paginated users list |
| `/admin/users/get/<id>`, `/admin/users/view/<id>` | GET | `GET /api/admin/users/{id}` | Single user detail |
| `/admin/users/add` | POST | `POST /api/admin/users` | Multipart user creation (BCrypt password) |
| `/admin/users/edit/<id>` | POST | `PUT /api/admin/users/{id}` | Multipart user update |
| `/admin/users/delete/<id>` | POST | `DELETE /api/admin/users/{id}` | Deletes user |
| `/admin/medicines` | GET | `GET /api/admin/medicines?page=1&size=10` | Paginated medicines list |
| `/admin/medicines/get/<id>`, `/admin/medicines/view/<id>` | GET | `GET /api/admin/medicines/{id}` | Single medicine detail |
| `/admin/medicines/add` | POST | `POST /api/admin/medicines` | Multipart medicine creation |
| `/admin/medicines/edit/<id>` | POST | `PUT /api/admin/medicines/{id}` | Multipart medicine update |
| `/admin/medicines/delete/<id>` | POST | `DELETE /api/admin/medicines/{id}` | Deletes medicine |
| `/admin/orders` | GET | `GET /api/admin/orders?page=1&size=10` | Paginated orders from `all_orders` |
| `/admin/orders/get/<id>`, `/admin/orders/view/<id>` | GET | `GET /api/admin/orders/{id}` | Single order detail |
| `/admin/orders/add` | POST | `POST /api/admin/orders` | Creates order across `all_orders`, `orders`, `dborders` |
| `/admin/orders/edit/<id>` | POST | `PUT /api/admin/orders/{id}` | Adjusts stock on quantity delta, updates all 3 order tables |
| `/admin/orders/update_status/<id>` | POST | `PATCH /api/admin/orders/{id}/status` | Updates status across all 3 order tables |
| `/admin/orders/delete/<id>` | POST | `DELETE /api/admin/orders/{id}` | Deletes order across all 3 order tables |
| `/admin/settings` | GET, POST | `GET /api/admin/settings`, `PUT /api/admin/settings` | Site info + payment flags (`bkash`, `nagad`, `rocket`, `cod`) |
| `/admin/reports` | GET | `GET /api/admin/reports` | Monthly sales, top 5 medicines, 12-month user growth |
| `/admin/export/<report_type>` | GET | `GET /api/admin/export/{reportType}` | CSV stream for `sales`, `users`, `medicines`, `orders` |
| `/admin/update_profile` | POST | `PUT /api/admin/profile` | Updates admin profile & avatar in database |

## 6. Live Chat (WebSocket STOMP + REST)

| Original SocketIO / Route | Spring Boot Equivalent | Auth | Notes |
|---|---|---|---|
| `io()` connect + `join` | STOMP connect `/ws` + subscribe `/topic/user.{userId}` or `/topic/admin` | JWT / Authenticated | Enforces customer/admin channel isolation |
| `send_message` | STOMP `@MessageMapping("/chat.send")` (`/app/chat.send`) | Authenticated | Persists to `chat_messages` & routes to target topic |
| (Customer chat history) | `GET /api/chat/history` | Authenticated | Loads customer's persisted conversation with admin |
| `/admin/chat/customers` | `GET /api/admin/chat/customers` | Admin | Lists customer threads with unread count ordered by latest timestamp |
| `/admin/chat/messages/<customer_id>` | `GET /api/admin/chat/messages/{customerId}` | Admin | Loads conversation & marks customer messages `is_read = true` |
