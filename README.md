# Product Management & Order Processing System

A Spring Boot backend implementing a **Product Management & Order Processing System** with role-based access control (`USER`, `ADMIN`, `SUPER_ADMIN`), JWT authentication, layered architecture, DTOs, Jakarta Bean Validation, custom exceptions with global handling, and strict inventory & pre-payment cart validation rules.

---

## Tech Stack

- **Java 21** & **Spring Boot 3.2.2**
- **Spring Web** (REST API)
- **Spring Data JPA / Hibernate**
- **Spring Security + JWT** (`jjwt 0.11.5`)
- **Jakarta Bean Validation** (`spring-boot-starter-validation`)
- **Database Support**: PostgreSQL (default), MySQL (`mysql` profile), H2 (`h2` / `test` profiles)
- **Testing**: JUnit 5 + Spring Boot Test + `MockMvc`

---

## Layered Architecture

```text
src/main/java/com/pmops/
├── config/       # DataSeeder (roles & default accounts)
├── controller/   # REST controllers with @Valid & @PreAuthorize
├── dto/          # Request/Response DTOs with validation annotations
├── entity/       # JPA entities mapped to all 10 database tables
├── exception/    # Custom exceptions & @RestControllerAdvice GlobalExceptionHandler
├── repository/   # Spring Data JPA repositories (including pessimistic inventory lock)
├── security/     # JWT provider, filter, CustomUserDetails, SecurityConfig
└── service/      # Business logic, transactional checkout, inventory validation
```

---

## Setup & Running Locally

### 1. Prerequisites
- JDK 21+
- Maven 3.9+ (or IntelliJ bundled Maven)
- PostgreSQL 14+ or MySQL 8+ (optional: use `h2` profile for zero-setup in-memory run)

### 2. Database Configuration

#### Option A: PostgreSQL (Default)
Create a database named `pmops_db`:
```sql
CREATE DATABASE pmops_db;
```
Configure credentials via environment variables (or `src/main/resources/application.properties`):
- `DB_URL=jdbc:postgresql://localhost:5432/pmops_db`
- `DB_USERNAME=postgres`
- `DB_PASSWORD=postgres`

Run:
```bash
mvn spring-boot:run
```

#### Option B: MySQL
Configure credentials via environment variables (or `src/main/resources/application-mysql.properties`):
- `DB_URL=jdbc:mysql://localhost:3306/pmops_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`
- `DB_USERNAME=root`
- `DB_PASSWORD=root`

Run with `mysql` profile:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

#### Option C: In-Memory H2 (Quick Local Testing)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

### 3. Running Tests
```bash
mvn test
```

### 4. Web UI
Once the backend is running, open `http://localhost:8080/` (or your configured `SERVER_PORT`, e.g. `http://localhost:8090/`) in your browser for a built-in role-aware UI (`src/main/resources/static/`) supporting login/registration, storefront & cart validation, checkout, admin product/inventory management, and super-admin user/category/order management.

---

## Seeded Default Accounts

On startup, `DataSeeder` creates the three roles (`USER`, `ADMIN`, `SUPER_ADMIN`) and default demo accounts if they do not exist:

| Role | Username | Password |
| :--- | :--- | :--- |
| `SUPER_ADMIN` | `superadmin` | `SuperAdmin@123` |
| `ADMIN` | `admin` | `Admin@123` |
| `USER` | `user` | `User@123` |

---

## Database Schema

All 10 required tables are modeled via JPA entities and documented in [`docs/schema.sql`](docs/schema.sql):

| Table | Purpose | Key Columns & Relationships |
| :--- | :--- | :--- |
| `roles` | Role catalog | `id` (PK), `name` (`USER`, `ADMIN`, `SUPER_ADMIN`) |
| `users` | Application users | `id` (PK), `username`, `email`, `password`, `full_name`, `enabled`, `role_id` (FK -> `roles.id`) |
| `categories` | Product categories | `id` (PK), `name` (unique), `description`, `active` |
| `products` | Product catalog | `id` (PK), `name`, `sku` (unique), `description`, `price`, `enabled`, `category_id` (FK -> `categories.id`) |
| `inventory` | Product stock levels | `id` (PK), `product_id` (unique FK -> `products.id`), `quantity`, `version` |
| `addresses` | User shipping addresses | `id` (PK), `user_id` (FK -> `users.id`), `recipient_name`, `phone`, `street`, `city`, `state`, `postal_code`, `country`, `is_default` |
| `cart` | User shopping cart | `id` (PK), `user_id` (unique FK -> `users.id`), `validated`, `validated_at` |
| `cart_items` | Items inside a cart | `id` (PK), `cart_id` (FK -> `cart.id`), `product_id` (FK -> `products.id`), `quantity`, unique `(cart_id, product_id)` |
| `orders` | Placed orders | `id` (PK), `order_number` (unique), `user_id` (FK -> `users.id`), `address_id` (FK -> `addresses.id`), `total_amount`, `status`, `payment_reference` |
| `order_items` | Line items of an order | `id` (PK), `order_id` (FK -> `orders.id`), `product_id` (FK -> `products.id`), `product_name`, `unit_price`, `quantity`, `line_total` |

---

## Inventory & Checkout Rules

1. **Mandatory Cart Validation Before Payment**:
   - Users must call `POST /api/cart/validate` before `POST /api/orders/checkout`.
   - Any add/update/remove operation on the cart automatically resets `validated = false`.
   - Attempting checkout on an unvalidated or empty cart throws `InvalidCartException` (`400 Bad Request`).
2. **Checkout Fails if Inventory Is Insufficient**:
   - Inside the `@Transactional` checkout flow, inventory rows are locked (`PESSIMISTIC_WRITE`) and re-checked before payment & deduction.
   - If stock dropped below the requested quantity (or a product was disabled), `InsufficientInventoryException` (`409 Conflict`) or `InvalidCartException` (`400 Bad Request`) is thrown and the transaction rolls back completely.
3. **Inventory Reduces After Successful Order**:
   - Stock quantities are deducted atomically only after validation and payment authorization succeed, and the cart is cleared.

---

## API Reference

### Authentication (Public)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Register a new `USER` account and receive JWT |
| `POST` | `/api/auth/login` | Authenticate and receive JWT |

### USER Endpoints (`USER`, `ADMIN`, `SUPER_ADMIN`)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/categories` | List active categories |
| `GET` | `/api/products` | List enabled products (optional `?categoryId=`) |
| `GET` | `/api/products/category/{categoryId}` | View enabled products by category |
| `GET` | `/api/products/{id}` | View single enabled product |
| `GET` | `/api/cart` | View current user's cart |
| `POST` | `/api/cart/items` | Add item to cart (validates stock) |
| `PUT` | `/api/cart/items/{productId}` | Update cart item quantity |
| `DELETE` | `/api/cart/items/{productId}` | Remove item from cart |
| `POST` | `/api/cart/validate` | Validate cart before payment |
| `GET` | `/api/addresses` | List user's addresses |
| `POST` | `/api/addresses` | Add shipping address |
| `DELETE` | `/api/addresses/{id}` | Delete user's address |
| `POST` | `/api/orders/checkout` | Checkout & place order |
| `GET` | `/api/orders/my` | View current user's orders |
| `GET` | `/api/orders/{id}` | View a specific order belonging to user |

### ADMIN Endpoints (`ADMIN`, `SUPER_ADMIN`)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/admin/products` | List all products (including disabled) |
| `POST` | `/api/admin/products` | Add product with initial inventory |
| `PUT` | `/api/admin/products/{id}` | Update product details |
| `PATCH` | `/api/admin/products/{id}/price` | Update product price |
| `PUT` | `/api/admin/products/{id}/inventory` | Update product inventory quantity |
| `PATCH` | `/api/admin/products/{id}/status` | Enable/Disable product |
| `PATCH` | `/api/admin/products/{id}/category` | Assign product category |

### SUPER_ADMIN Endpoints (`SUPER_ADMIN` only)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/super-admin/users` | List all users |
| `GET` | `/api/super-admin/users/{id}` | Get user details |
| `POST` | `/api/super-admin/users` | Create user with any role |
| `PATCH` | `/api/super-admin/users/{id}/role` | Change user role |
| `PATCH` | `/api/super-admin/users/{id}/status` | Enable/Disable user account |
| `GET` | `/api/super-admin/categories` | List all categories |
| `POST` | `/api/super-admin/categories` | Create category |
| `PUT` | `/api/super-admin/categories/{id}` | Update category |
| `DELETE` | `/api/super-admin/categories/{id}` | Delete category |
| `GET` | `/api/super-admin/orders` | View all orders across all users |

---

## Sample API Requests

Full HTTP collection available in [`docs/sample-requests.http`](docs/sample-requests.http).

### 1. Login as SUPER_ADMIN & Create Category
```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"superadmin","password":"SuperAdmin@123"}' | jq -r .accessToken)

curl -X POST http://localhost:8080/api/super-admin/categories \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Electronics","description":"Computers & Accessories","active":true}'
```

### 2. Login as ADMIN & Create Product
```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@123"}' | jq -r .accessToken)

curl -X POST http://localhost:8080/api/admin/products \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Mechanical Keyboard","sku":"KB-100","description":"RGB Keyboard","price":99.50,"quantity":10,"categoryId":1,"enabled":true}'
```

### 3. Register/Login as USER, Add Address, Cart, Validate & Checkout
```bash
USER_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"user","password":"User@123"}' | jq -r .accessToken)

# Add Address
curl -X POST http://localhost:8080/api/addresses \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"recipientName":"Jane Doe","phone":"+1-555-0100","street":"123 Main St","city":"Austin","state":"TX","postalCode":"78701","country":"USA","isDefault":true}'

# Add Item to Cart
curl -X POST http://localhost:8080/api/cart/items \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}'

# Validate Cart (Mandatory before payment)
curl -X POST http://localhost:8080/api/cart/validate \
  -H "Authorization: Bearer $USER_TOKEN"

# Checkout & Place Order
curl -X POST http://localhost:8080/api/orders/checkout \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"addressId":1,"paymentMethod":"CARD"}'
```
