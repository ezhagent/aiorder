# Web Order Mall — Online Shopping Mall System

A full-stack online shopping mall course project with a complete e-commerce workflow:
browsing, cart, checkout, simulated payment, shipping, receipt confirmation and
product reviews, plus a full administrator console with role-based access control.

## Main features

**Shop (USER role)**
- Register / log in / log out, profile management
- Browse products, filter by category, keyword search, sort by price/sales
- Product detail page with description and reviews
- Shopping cart: add (same product merges quantities), change quantity, select items, remove
- Delivery address book with a single default address
- Checkout from selected cart items; order total is recalculated on the backend
- Simulated payment, order cancellation (stock restored), confirm receipt
- Review purchased products (only from own COMPLETED orders, one review per order-product)

**Admin console (ADMIN role)**
- Dashboard: users / products / orders / sales totals, orders by status (pie),
  top-selling products (bar) — rendered with ECharts
- Category management (add / edit / delete)
- Product management (CRUD, image upload, publish / unpublish, stock)
- Order management (search, details, ship paid orders)
- User management (enable / disable accounts)
- Review management (list / delete)

**Internationalization**
- The whole UI is available in **English, 日本語 and 中文** — switch languages with
  the 🌐 selector in the top-right corner (mall header, admin header and the
  login/register pages); the choice is remembered in the browser
- Element Plus built-in texts (pagination, dialogs) switch together with the UI
- Backend business/validation error messages are localized too: the frontend
  sends `Accept-Language` and Spring resolves messages from
  `i18n/messages*.properties`

**Business rules enforced on the backend**
- Order creation is transactional: stock is deducted atomically
  (`UPDATE ... WHERE stock >= n`), prices come from the database, and the whole
  order rolls back if any step fails
- Order status machine: `PENDING_PAYMENT → PENDING_SHIPMENT → SHIPPED → COMPLETED`,
  with `CANCELLED` only from `PENDING_PAYMENT` (stock restored)
- Order items store a snapshot (name / image / price) — later product edits do
  not change historical orders
- All admin APIs require the ADMIN role (Sa-Token); frontend guards are UX only

## Technology stack

| Layer    | Technology |
|----------|------------|
| Backend  | Java 17, Spring Boot 3.3, Maven, MyBatis-Plus 3.5, Sa-Token 1.39, BCrypt (spring-security-crypto), Jakarta Validation, springdoc-openapi |
| Database | MySQL 8.x (MariaDB 10.x compatible) |
| Frontend | Vue 3, Vite 5, Vue Router 4, Pinia 2, Axios, Element Plus 2.8, ECharts 5, vue-i18n 9 |

## Directory structure

```
web_order/
├── backend/                  # Spring Boot application
│   ├── pom.xml
│   ├── upload/               # product images (served at /upload/**)
│   └── src/main/java/com/example/weborder/
│       ├── controller/       # REST controllers (admin/ = ADMIN-only APIs)
│       ├── service/          # business logic (+ impl/)
│       ├── mapper/           # MyBatis-Plus mappers
│       ├── entity/  dto/  vo/  enums/
│       ├── config/           # Sa-Token, MyBatis-Plus, CORS, upload dir
│       ├── common/           # Result<T> response wrapper
│       └── exception/        # BusinessException + global handler
├── frontend/                 # Vue 3 single-page application
│   └── src/
│       ├── api/              # centralized axios instance + API modules
│       ├── stores/           # Pinia (auth)
│       ├── router/           # routes + login/admin guards
│       ├── layouts/          # mall layout, admin layout
│       ├── views/            # user pages + views/admin/ console pages
│       └── components/       # ProductCard, ReviewDialog
├── database/
│   ├── schema.sql            # table definitions
│   └── data.sql              # seed data (accounts, categories, 20 products, ...)
└── README.md
```

## Environment requirements

- JDK 17+
- Maven 3.6+
- MySQL 8.x **or** MariaDB 10.x
- Node.js 18+ and npm

## 1. Initialize the database

Create the database and application user, then import the scripts:

```bash
mysql -u root -p
```

```sql
CREATE DATABASE mall CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'mall'@'localhost' IDENTIFIED BY 'mall123';
GRANT ALL PRIVILEGES ON mall.* TO 'mall'@'localhost';
FLUSH PRIVILEGES;
EXIT;
```

```bash
mysql -u mall -pmall123 mall < database/schema.sql
mysql -u mall -pmall123 mall < database/data.sql
```

(On MariaDB use the `mariadb` client with the same commands.)

## 2. Configure and start the backend

Database connection settings live in `backend/src/main/resources/application.yml`
(defaults: `localhost:3306`, database `mall`, user `mall` / `mall123` — change them
if your setup differs).

```bash
cd backend
mvn spring-boot:run
```

The API starts on <http://localhost:8080>. Run it from the `backend/` directory so
product images in `backend/upload/` are served at `/upload/**`.
Interactive API documentation: <http://localhost:8080/swagger-ui.html>.

## 3. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The Vite dev server proxies `/api` and `/upload`
to the backend on port 8080.

## Test accounts

| Role  | Username | Password |
|-------|----------|----------|
| ADMIN | `admin`  | `admin123` |
| USER  | `user`   | `user123`  |
| USER  | `user2`  | `user123`  |

The password hashes in `data.sql` are real BCrypt hashes of these passwords.

## Complete testing workflow

1. **Register** a new account (or log in as `user` / `user123`).
2. **Browse** the homepage, open a category, **search** for e.g. "SwiftBook",
   sort by price, open a **product detail** page.
3. **Add to cart**, adjust quantities in the cart, tick the items to buy.
4. **Checkout**: pick a delivery address (create one under
   *Profile menu → Addresses* if needed) and place the order.
5. On the order page click **Pay now** (simulated payment) —
   the order becomes *Pending shipment*.
6. Log in as `admin` / `admin123` → the admin console opens →
   **Orders** → find the order → **Ship**.
7. Back as `user`: *My Orders* shows *Shipped* → **Confirm receipt** →
   order becomes *Completed*.
8. Click **Review**, rate the product and submit; the review now appears
   on the product detail page.
9. As admin, explore **Dashboard**, manage **Categories** / **Products**
   (publish, unpublish, upload an image), disable a user under **Users**,
   and moderate **Reviews**.
10. Extra checks: cancelling an unpaid order restores stock; paying twice is
    rejected; a disabled user cannot log in; a USER token gets 403 on
    `/api/admin/**`.

## Notes

- Payment is **simulated** — no real payment gateway is integrated.
- Seed order #3 (user `user`) is pending payment, order #2 (user `user2`) is
  shipped, order #1 is completed and already reviewed, so every order state can
  be demonstrated immediately after import.
