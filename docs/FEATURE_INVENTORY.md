# MediHome Complete Feature Inventory

| ID | Category | Original Feature | Original Location | Migration Status |
|---|---|---|---|---|
| F-01 | Auth | User registration with email uniqueness, password confirmation, 6-digit verification code & 10-minute expiry | `app.py` `/signup` | Migrated (`POST /api/auth/signup`) |
| F-02 | Auth | Re-registration update for unverified existing email accounts | `app.py` `/signup` | Migrated (`AuthService.signup`) |
| F-03 | Auth | Email verification code validation & expiry check | `app.py` `/verify` | Migrated (`POST /api/auth/verify`) |
| F-04 | Auth | Login with email/password, verified check, role-based redirect (`admin` vs `customer`) | `app.py` `/login` | Migrated (`POST /api/auth/login`) |
| F-05 | Auth | Customer & Admin logout | `app.py` `/logout`, `/admin/logout` | Migrated (`POST /api/auth/logout`) |
| F-06 | Email | SMTP HTML verification email & order confirmation email | `send_email`, `send_order_email` | Migrated (`EmailService` + Spring Mail) |
| F-07 | Home | Storefront landing page: top 4 best-selling medicines, categories, latest 3 reviews, platform stats (`total_users`, `total_medicines`, `total_orders`, `total_prescriptions`) | `app.py` `/` | Migrated (`GET /api/home`) |
| F-08 | Catalog | Medicines catalog with search, category filter, price range, availability, min rating, 12-per-page pagination | `app.py` `/medicines`, `/medicines/<category>` | Migrated (`GET /api/medicines`) |
| F-09 | Catalog | Medicine details view + 4 category-matched/random recommended medicines | `app.py` `/medicine_details/<id>` | Migrated (`GET /api/medicines/{id}`) |
| F-10 | Cart | Add to cart (AJAX & form) with stock validation and duplicate item quantity increment | `app.py` `/add_to_cart`, `/add_to_cart_from_recommendations` | Migrated (`POST /api/cart/items`) |
| F-11 | Cart | Cart view with subtotal, 50 BDT delivery fee, 10% tax, top-selling recommendations, recently viewed medicines | `app.py` `/cart` | Migrated (`GET /api/cart`) |
| F-12 | Cart | Cart quantity increase/decrease (with stock check & min=1), item removal, clear cart | `app.py` `/update_cart` | Migrated (`PUT /api/cart/items/{id}`, `DELETE /api/cart/items/{id}`, `DELETE /api/cart`) |
| F-13 | Checkout | Buy Now direct checkout for single medicine + quantity | `app.py` `/buy_now`, `/checkout/<id>/<qty>` | Migrated (`POST /api/checkout/preview`) |
| F-14 | Checkout | Dynamic Dhaka vs Outside Dhaka delivery fee options (`standard`, `fast`, `sameday`) | `app.py` `/checkout` | Migrated (`CheckoutService`) |
| F-15 | Checkout | Promo code validation (`is_active`, date window, `used_count < max_uses`, single use per user in `user_promo_codes`) | `app.py` `/checkout`, `/place_order` | Migrated (`POST /api/checkout/promo`) |
| F-16 | Orders | Place order across `orders`, `all_orders`, `dborders`, update `medicines` stock/sold, record promo usage, clear cart, send confirmation email | `app.py` `/place_order` | Migrated (`POST /api/orders`) |
| F-17 | Orders | Order confirmation summary by comma-separated order IDs | `app.py` `/order_confirmation/<order_ids>` | Migrated (`GET /api/orders/confirmation`) |
| F-18 | Orders | Invoice view with owner/admin permission check, line items, subtotal, delivery fee, discount, 5% tax, total, `number_to_words`, print/download | `app.py` `/invoice/<order_ids>` | Migrated (`GET /api/orders/invoice`) |
| F-19 | Dashboard | Customer dashboard: profile, total orders, total spent, recent 5 orders, all orders with estimated delivery (+3 days), prescriptions, ordered medicines list | `app.py` `/dashboard` | Migrated (`GET /api/dashboard`) |
| F-20 | Dashboard | Update customer profile (name, email, phone, address, profile image upload) | `app.py` `/update_profile` | Migrated (`PUT /api/dashboard/profile`) |
| F-21 | Dashboard | Change password with current password check & confirmation match | `app.py` `/change_password` | Migrated (`PUT /api/dashboard/password`) |
| F-22 | Dashboard | Reorder specific order or most recent order directly to checkout | `app.py` `/reorder_order/<id>`, `/reorder_most_recent` | Migrated (`POST /api/dashboard/reorder/{id}`, `POST /api/dashboard/reorder/latest`) |
| F-23 | Prescriptions | Dedicated prescription upload page + dashboard prescription upload (`png, jpg, jpeg, gif, pdf` up to 16MB) | `app.py` `/upload_prescription_page`, `/handle_prescription_upload`, `/upload_prescription` | Migrated (`POST /api/prescriptions`, `GET /api/prescriptions`) |
| F-24 | Prescriptions | Create order from uploaded prescription (writes to `all_orders`, `orders`, `dborders` & updates prescription status to `Order Created`) | `app.py` `/create_order_from_prescription` | Migrated (`POST /api/prescriptions/{id}/order`) |
| F-25 | Reviews | Submit medicine review (rating 1–5 + quote) for ordered medicines; display latest reviews on home | `app.py` `/submit_review` | Migrated (`POST /api/reviews`, `GET /api/reviews/eligible-medicines`) |
| F-26 | Marketing | Contact form submission (`contact_messages`) & newsletter subscription (`newsletter_subscribers` duplicate check) | `app.py` `/contact`, `/subscribe` | Migrated (`POST /api/contact`, `POST /api/newsletter/subscribe`) |
| F-27 | Content | Static/Informational & Coming Soon pages (`about`, `services`, `medicine_delivery`, `health_consultation`, `lab_tests`, `healthcare_products`, `terms`, `privacy`, `faq`, `shipping_policy`, `returns`, `track_order`) | `app.py` static & coming_soon routes | Migrated (Independent HTML pages + router) |
| F-28 | Admin | Admin dashboard KPIs (total sales, users, orders, medicines), recent activity feed, pending/new orders | `app.py` `/admin_dashboard` | Migrated (`GET /api/admin/dashboard`) |
| F-29 | Admin | Admin User Management (paginated list, add with image, edit with image, delete, get/view JSON) | `app.py` `/admin/users*` | Migrated (`GET/POST/PUT/DELETE /api/admin/users*`) |
| F-30 | Admin | Admin Medicine Management (paginated list, add with image, edit with image, delete, get/view JSON) | `app.py` `/admin/medicines*` | Migrated (`GET/POST/PUT/DELETE /api/admin/medicines*`) |
| F-31 | Admin | Admin Order Management (paginated list, add, edit with stock delta check, quick status update, delete across all 3 order tables, get/view JSON) | `app.py` `/admin/orders*` | Migrated (`GET/POST/PUT/PATCH/DELETE /api/admin/orders*`) |
| F-32 | Admin | Admin Settings (`site_name`, `site_email`, `site_phone`, `site_address`, `bkash_enabled`, `nagad_enabled`, `rocket_enabled`, `cod_enabled`) | `app.py` `/admin/settings` | Migrated (`GET/PUT /api/admin/settings`) |
| F-33 | Admin | Admin Reports (monthly sales, top 5 medicines, 12-month user growth) & CSV export (`sales`, `users`, `medicines`, `orders`) | `app.py` `/admin/reports`, `/admin/export/<type>` | Migrated (`GET /api/admin/reports`, `GET /api/admin/export/{type}`) |
| F-34 | Admin | Admin Profile Update (name, email, phone, bio, avatar upload) | `app.py` `/admin/update_profile` | Migrated (`PUT /api/admin/profile`) |
| F-35 | Live Chat | Customer-to-Admin & Admin-to-Customer real-time messaging (`join`, `send_message`, `receive_message`), message persistence, unread count, customer list, message history & mark-as-read | `app.py` Socket.IO + `/admin/chat/*` + `contact.html` + `customer.html` + `admin_chat.html` | Migrated (Spring WebSocket STOMP `/ws` + `/api/chat/*` + `/api/admin/chat/*`) |
