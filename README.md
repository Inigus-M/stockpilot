# StockPilot Inventory & Order Management System

StockPilot is a console-based (CLI) Java SE application designed to manage inventory, track customers, process retail orders with transaction safety, generate streams-based analytical reports, and safely handle concurrent flash sale scenarios.

---

## 1. Tech Stack & Prerequisites
- **Language**: Java 21 (JDK 21 LTS)
- **Build Tool**: Maven 3.x
- **Database**: H2 Database (Embedded file mode, stored in `./db/stockpilot.db`)
- **Testing**: JUnit 5 Jupiter

---

## 2. Setup & Execution Instructions

### A. Build the Project (Compile & Test)
Build the runnable JAR and run the JUnit 5 tests by executing:
```bash
mvn clean package
```

### B. Run the Application
Start the console application by executing the packaged JAR:
```bash
java -jar target/stockpilot-1.0.0.jar
```

*Note: The application automatically initializes the H2 database and runs `schema.sql` on startup if tables are not found. It will also seed default customers if the customer table is empty.*

---

## 3. Database Schema Description

The application persists data in an embedded H2 relational database. The schema structure defined in [schema.sql](src/main/resources/schema.sql) is as follows:

```mermaid
erDiagram
    CUSTOMERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : ordered
    
    CUSTOMERS {
        int id PK
        varchar name
        varchar email UK
        varchar phone
    }
    PRODUCTS {
        int id PK
        varchar sku UK
        varchar name
        varchar category
        decimal price
        int stock_quantity
    }
    ORDERS {
        int id PK
        int customer_id FK
        timestamp order_date
        decimal total_price
        decimal discount_amount
        varchar discount_applied
        varchar status
    }
    ORDER_ITEMS {
        int id PK
        int order_id FK
        int product_id FK
        varchar sku
        varchar name
        int quantity
        decimal unit_price
        decimal price_after_discount
    }
```

### Tables & Relationships
1. **`products`**: Stores catalog items. SKU has a unique index (`UK`) and is validated against the format `^[A-Z]{3}-\d{4}$`.
2. **`customers`**: Stores retail customers. Email has a unique index. Email and phone formats are regex validated before insertion.
3. **`orders`**: Stores transaction headers. Linked to a customer via a foreign key (`customer_id`).
4. **`order_items`**: Stores detail lines of an order. Linked to `orders` via a cascade foreign key, and `products` via a foreign key. Eagerly loaded.

---

## 4. Race Condition & Concurrency Write-up

### The Concurrency Problem (Race Condition)
During high-traffic events like a "Flash Sale", multiple checkout threads for the same limited-stock product can execute concurrently. 
Without synchronization, a race condition occurs because the stock checking and stock updating operations are not atomic:
1. **Thread A** reads the stock of a product (e.g. SKU: `FLA-9999`, Current Stock: 10).
2. **Thread B** reads the stock of the same product concurrently (Current Stock: 10).
3. Both threads check if stock is sufficient (10 >= 1). Both see "Yes".
4. **Thread A** updates the stock to 9 and saves the order.
5. **Thread B** updates the stock to 9 (based on its stale read of 10) and saves the order.
6. The product ends up being sold twice, but the database stock only decrements by 1 (or stock goes negative/oversold if more threads interleave).

### Our Synchronization Solution
To fix the race condition, we implemented a double-safety approach in [OrderService.java](src/main/java/com/stockpilot/service/OrderService.java):
1. **Service-Level Locking**: We introduced a static `ReentrantLock` (`checkoutLock`) around the checkout transaction logic in the synchronized checkout flow. When a thread executes `placeOrderSynchronized(...)`, it acquires the lock, ensuring that only one thread can query stock and update it at a time. Other threads queue up, making the read-check-decrement operations sequential and atomic.
2. **Transactional Integrity**: The checkout is wrapped inside a database transaction (`commit`/`rollback`). Database reads and updates are done under auto-commit = false, and any failure rolls back all queries.

The simulator [FlashSaleSimulator.java](src/main/java/com/stockpilot/concurrent/FlashSaleSimulator.java) runs concurrent threads to demonstrate this:
- **Unsynchronized mode**: Injects a 50ms sleep between stock check and stock update. This consistently demonstrates the race condition, resulting in an oversold stock status in the console logs.
- **Synchronized mode**: Uses `ReentrantLock` to serialize threads, showing that exactly 10 orders succeed and stock ends at exactly 0.

---

## 5. Feature Checklist

### Pass Tier
- [x] Maven project builds (`mvn clean package`) and Runnable JAR executes.
- [x] OOP domain model with encapsulation + polymorphic discount policies.
- [x] JDBC persistence (using dynamic connection proxies for transaction handling).
- [x] Checkout flow: stock check + decrement + atomic order saving.
- [x] Custom exceptions (`DataAccessException`, `InsufficientStockException`, etc.) safely handled.
- [x] Regex validations for SKU, email, and phone formats.
- [x] Generic repository interface `Repository<T, ID>` implemented.

### Good Tier
- [x] Checkout flow is a transactional unit (commit/rollback atomicity).
- [x] Stream-based analytics reports (total revenue, top-N, revenue by category, low-stock alerts).
- [x] CSV catalog import + invoice/report exports to the `output/` directory.
- [x] Lambdas + functional interfaces (`PricingRule`, comparators).

### Excellent Tier
- [x] Concurrent flash-sale simulator with ReentrantLock synchronization (prevents overselling).
- [x] Meaningful JUnit 5 test suite (covering validation, service logic, and transaction rollbacks).
- [x] Clean layered architecture (SQL isolated in repositories, business logic in services, Main as CLI controller).
- [x] `BigDecimal` used for all monetary calculations.
- [x] Verified transaction rollback (tested via mock FORCE_FAIL rollback validation).
- [x] Background auto-export daemon thread with scheduler and graceful shutdown integration.
- [x] Comprehensive README with setup documentation, database diagram, feature checklist, and concurrency write-up.
