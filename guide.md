# MedLab Microservices — Integration Guide
**For: Team Lead | Environment: IntelliJ IDEA + Local MySQL**
**Status: All 10 services integrated and running**

---

## Part 0 — Pre-Flight Checklist

All file changes must be applied before starting any service.

### auth-service
| File | Change |
|---|---|
| `application.properties` | `spring.application.name=user-service`, port=8081, Eureka enabled, Config Server added |
| `security/JwtFilter.java` | `new SimpleGrantedAuthority(role)` — no `ROLE_` prefix, Swagger skip added |
| `config/SecurityConfig.java` | Swagger paths added to permitAll |
| `config/OpenApiConfig.java` | NEW — adds Authorize button to Swagger |
| `controller/AdminController.java` | `hasRole` → `hasAuthority` |
| `controller/LabController.java` | `hasRole` → `hasAuthority` |
| `controller/PatientController.java` | `hasRole` → `hasAuthority` |

### patient_service
| File | Change |
|---|---|
| `application.properties` | Port=8086, Eureka enabled, Config Server added |
| `security/JwtFilter.java` | No `ROLE_` prefix, Swagger skip added |
| `config/SecurityConfig.java` | Swagger paths added to permitAll |
| `config/OpenApiConfig.java` | NEW — adds Authorize button to Swagger |
| `controller/PatientController.java` | `hasRole` → `hasAuthority` |

### inventory-service
| File | Change |
|---|---|
| `application.yaml` | `app.jwt.secret` → `jwt.secret`, Eureka added, springdoc fixed, Config Server added |
| `security/JwtUtil.java` | Hardcoded secret → `@Value("${jwt.secret}")` |
| `security/JwtFilter.java` | No `ROLE_` prefix, Swagger skip added |
| `security/SecurityConfig.java` | Swagger paths added to permitAll |

### billing-service
| File | Change |
|---|---|
| `application.yml` | Eureka enabled, Feign URL overrides removed |
| `security/JwtFilter.java` | No `ROLE_` prefix |
| `controller/BillingController.java` | `hasAnyRole` → `hasAnyAuthority` |
| `controller/PaymentController.java` | `hasAnyRole` → `hasAnyAuthority` |
| `config/FeignClientConfig.java` | NEW — JWT token relay for Feign calls |
| `client/UserClient.java` | Points to `Notification_service`, endpoint `/notification` |
| `client/UserClientFallback.java` | Updated for `username` field |
| `dto/NotificationRequest.java` | `userId: Long` → `username: String` |
| `dto/GenerateInvoiceRequest.java` | Added `patientUsername` field |
| `dto/PaymentRequest.java` | Added `patientUsername` field |
| `service/BillingService.java` | Uses `patientUsername` for notifications |
| `service/PaymentService.java` | Uses `patientUsername` for notifications |

### order-service
| File | Change |
|---|---|
| `application.properties` | JWT secret corrected, Eureka enabled, Config Server added |
| `security/JwtFilter.java` | No `ROLE_` prefix |
| `controller/OrderController.java` | `hasAnyAuthority('ROLE_X')` → `hasAnyAuthority('X')` |

### lps (lab-processing-service)
| File | Change |
|---|---|
| `application.properties` | Port=8083, Eureka trailing slash fixed, Config Server added |
| `pom.xml` | `spring-cloud.version=2025.1.1`, `dependencyManagement` block added, `h2console` removed, openfeign uncommented |
| `LpsApplication.java` | `@EnableFeignClients` added |
| `security/JwtFilter.java` | No `ROLE_` prefix |
| `controller/ProcessingJobController.java` | `hasRole` → `hasAuthority`, `LAB_ADMIN` → `ADMIN` |
| `service/impl/ProcessingJobServiceImpl.java` | Billing stub → real Feign call |
| `client/BillingClient.java` | NEW — Feign client to billing-service |
| `client/BillingClientFallback.java` | NEW — fallback |
| `client/BillingInvoiceRequest.java` | NEW — request body DTO with `patientUsername` |
| `config/FeignAuthInterceptor.java` | NEW — JWT token relay |

### Notification_service
| File | Change |
|---|---|
| `application.properties` | Port=8087, Eureka added, Config Server added |
| `security/JwtFilter.java` | No `ROLE_` prefix, Swagger skip added |
| `controller/NotificationController.java` | `hasRole` → `hasAuthority` |

### api-gateway (NEW project)
| File | Description |
|---|---|
| `ApiGatewayApplication.java` | Main class with `@EnableDiscoveryClient` |
| `filter/JwtAuthFilter.java` | Global JWT validation — rejects invalid tokens with 401 before routing |
| `config/SwaggerConfig.java` | Aggregates all service Swagger docs into one UI |
| `application.yml` | Port 8090, all routing rules, Eureka, JWT secret, springdoc config |
| `pom.xml` | Spring Cloud Gateway, Eureka client, JWT, springdoc-webflux |
| `Dockerfile` | Standard eclipse-temurin:21 image |

### config-server (NEW project)
| File | Description |
|---|---|
| `ConfigServerApplication.java` | Main class with `@EnableConfigServer` + `@EnableDiscoveryClient` |
| `application.yml` | Port 8888, native profile, Eureka config |
| `config/application.yml` | Shared config pushed to ALL services (JWT secret, Eureka, JPA, actuator) |
| `config/user-service.yml` | auth-service specific config |
| `config/patient_service.yml` | patient_service specific config |
| `config/order-service.yml` | order-service specific config |
| `config/lps.yml` | lps specific config |
| `config/inventory-service.yml` | inventory-service specific config |
| `config/billing-service.yml` | billing-service specific config |
| `config/Notification_service.yml` | Notification_service specific config |
| `Dockerfile` | Standard eclipse-temurin:21 image |

---

## Part 1 — Prerequisites (one-time setup)

### 1.1 MySQL Databases
```sql
CREATE DATABASE IF NOT EXISTS auth_db         CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS patient_db      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS inventory_db    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS billing         CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS medlab          CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS lab_processing  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 1.2 Environment Variables in IntelliJ
**Run → Edit Configurations → select service → Environment Variables**

**auth-service:**
```
DB_URL=jdbc:mysql://localhost:3306/auth_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USER=root
DB_PASSWORD=root
JWT_SECRET=thisisverysecuresecretkeyforjwttokengenerationandvalidationteam5medlab
```
**patient_service:**
```
DB_URL=jdbc:mysql://localhost:3306/patient_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USER=root
DB_PASSWORD=root
JWT_SECRET=thisisverysecuresecretkeyforjwttokengenerationandvalidationteam5medlab
```
**Notification_service:**
```
DB_URL=jdbc:mysql://localhost:3306/notification_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USER=root
DB_PASSWORD=root
JWT_SECRET=thisisverysecuresecretkeyforjwttokengenerationandvalidationteam5medlab
```
inventory-service, billing-service, order-service, lps, config-server, api-gateway — credentials hardcoded in their config files.

---

## Part 2 — Startup Order

Start in this exact order. Wait for **"Started … in … seconds"** before starting the next.

| # | Service | Port | Main class |
|---|---|---|---|
| 1 | discovery-server | 8761 | `ServerApplication` |
| 2 | **config-server** | **8888** | `ConfigServerApplication` |
| 3 | auth-service | 8081 | `AuthServiceApplication` |
| 4 | patient_service | 8086 | `PatientServiceApplication` |
| 5 | inventory-service | 8084 | `InventoryServiceApplication` |
| 6 | order-service | 8082 | `OrderServiceApplication` |
| 7 | lps | 8083 | `LpsApplication` |
| 8 | Notification_service | 8087 | `NotificationServiceApplication` |
| 9 | billing-service | 8085 | `BillingServiceApplication` |
| 10 | **api-gateway** | **8090** | `ApiGatewayApplication` |

> Config Server starts right after Eureka so all services can pull their config on startup.
> API Gateway starts last — it needs all services registered in Eureka before it can route to them.

### Verify Eureka
Open `http://localhost:8761` — all 9 services must appear (config-server + all 7 + gateway):
```
USER-SERVICE          8081  ✅
PATIENT_SERVICE       8086  ✅
INVENTORY-SERVICE     8084  ✅
ORDER-SERVICE         8082  ✅
LPS                   8083  ✅
NOTIFICATION_SERVICE  8087  ✅
BILLING-SERVICE       8085  ✅
CONFIG-SERVER         8888  ✅
API-GATEWAY           8090  ✅
```

### Verify Config Server
Open `http://localhost:8888/billing-service/default` — should return the billing config JSON. Try any service name to confirm the server is serving configs correctly.

---

## Part 3 — Entry Points

Once all services are up, **all external requests go through the API Gateway on port 8090**. Do not call individual service ports directly in production — use the gateway.

| What | URL |
|---|---|
| **All API calls** | `http://localhost:8090/...` |
| **Aggregated Swagger UI** | `http://localhost:8090/swagger-ui.html` |
| Eureka Dashboard | `http://localhost:8761` |
| Config Server health | `http://localhost:8888/actuator/health` |
| Gateway health | `http://localhost:8090/actuator/health` |

### Individual Swagger UIs (direct — for development/debugging only)
| Service | URL |
|---|---|
| auth-service | `http://localhost:8081/swagger-ui/index.html` |
| patient_service | `http://localhost:8086/swagger-ui/index.html` |
| inventory-service | `http://localhost:8084/swagger-ui/index.html` |
| order-service | `http://localhost:8082/swagger-ui/index.html` |
| lps | `http://localhost:8083/swagger-ui/index.html` |
| Notification_service | `http://localhost:8087/swagger-ui/index.html` |
| billing-service | `http://localhost:8085/swagger-ui/index.html` |

---

## Part 4 — One-Time User & Role Setup

### Step 4.1 — Register users
```
POST http://localhost:8090/auth/register
Body: {"username":"admin@lab.com","password":"Admin123"}

POST http://localhost:8090/auth/register
Body: {"username":"labtech@lab.com","password":"Technician123"}

POST http://localhost:8090/auth/register
Body: {"username":"patient@lab.com","password":"Patient123"}
```
Expected: `200 OK` — "User registered successfully"

### Step 4.2 — Update roles in MySQL (run once)
```sql
UPDATE auth_db.users SET role = 'ADMIN'    WHERE username = 'admin@lab.com';
UPDATE auth_db.users SET role = 'LAB_TECH' WHERE username = 'labtech@lab.com';
-- patient@lab.com stays PATIENT (default)
```

### Step 4.3 — Login and get tokens (repeat each session)
```
POST http://localhost:8090/auth/login
Body: {"username":"admin@lab.com","password":"Admin123"}
```
→ Copy `token` value → **ADMIN token**

```
POST http://localhost:8090/auth/login
Body: {"username":"labtech@lab.com","password":"Technician123"}
```
→ Copy `token` value → **LAB_TECH token**

```
POST http://localhost:8090/auth/login
Body: {"username":"patient@lab.com","password":"Patient123"}
```
→ Copy `token` value → **PATIENT token**

✅ Verify at [jwt.io](https://jwt.io): payload must show correct `role` field before testing.
> Tokens expire after 1 hour — re-login if you start getting 401 responses.

---

## Part 5 — Inventory Setup (run once after first startup)

### Step 5.1 — Add CBC test
```
POST http://localhost:8090/tests
Authorization: Bearer <ADMIN token>
Body:
{
  "code": "CBC",
  "name": "Complete Blood Count",
  "price": 45.00,
  "turnaroundHours": 24,
  "description": "Full blood panel"
}
```
Expected: `201 Created` with `"id": 1`

If you get 400 "already exists" → run `GET http://localhost:8090/tests` to confirm `id: 1` exists.

### Step 5.2 — Verify
```
GET http://localhost:8090/tests/1
Authorization: Bearer <any token>
```
Expected: CBC at `id: 1`, `price: 45.00` ✅

### Step 5.3 — Test role enforcement
```
POST http://localhost:8090/tests
Authorization: Bearer <PATIENT token>
```
Expected: `403 Forbidden` — PATIENT cannot add tests ✅

---

## Part 6 — Patient Service

### Step 6.1 — Create patient profile
```
POST http://localhost:8090/patient/addProfile
Authorization: Bearer <PATIENT token>
Body:
{
  "firstName": "John",
  "lastName": "Doe",
  "age": 35,
  "gender": "MALE",
  "phoneNumber": "9876543210",
  "email": "john@lab.com",
  "address": "123 Main St"
}
```
Expected: `200 OK` — "Profile created successfully."

### Step 6.2 — View profile
```
GET http://localhost:8090/patient/profile
Authorization: Bearer <PATIENT token>
```
Expected: `200 OK` — patient object ✅

---

## Part 7 — Order Service

### Step 7.1 — Create order
```
POST http://localhost:8090/orders/addOrder
Authorization: Bearer <PATIENT token>
Body:
{
  "patientId": 1,
  "tests": [1],
  "requestedBy": 1,
  "priority": "ROUTINE"
}
```
Expected: `201 Created` with `"id": 1`, `"status": "CREATED"`

### Step 7.2 — Collect sample
```
POST http://localhost:8090/orders/collectSample/1?collectedBy=1
Authorization: Bearer <ADMIN token>
```
Expected: `200 OK` — "Sample collected successfully"

### Step 7.3 — Verify status
```
GET http://localhost:8090/orders/viewOrder/1
Authorization: Bearer <PATIENT token>
```
Expected: `status: SAMPLE_COLLECTED` ✅

### Step 7.4 — Test cancel flow
```
POST http://localhost:8090/orders/addOrder
Authorization: Bearer <PATIENT token>
Body: {"patientId":1,"tests":[1],"requestedBy":1,"priority":"ROUTINE"}
```
Note new order ID (e.g. `2`), then:
```
POST http://localhost:8090/orders/cancelOrder/2
Authorization: Bearer <PATIENT token>

GET http://localhost:8090/orders/viewOrder/2
Authorization: Bearer <PATIENT token>
```
Expected: `status: CANCELLED` ✅

---

## Part 8 — Lab Processing Service (lps)

### Step 8.1 — Create processing job
```
POST http://localhost:8090/api/jobs
Authorization: Bearer <LAB_TECH token>
Body: {"sampleId": 1, "testId": 1}
```
Expected: job with `status: CREATED`, note `id` (e.g. `1`)

### Step 8.2 — Start processing
```
POST http://localhost:8090/api/jobs/1/start
Authorization: Bearer <LAB_TECH token>
```
Expected: `status: IN_PROCESS` ✅

### Step 8.3 — Mark QC pending
```
POST http://localhost:8090/api/jobs/1/qc
Authorization: Bearer <LAB_TECH token>
```
Expected: `status: QC_PENDING` ✅

### Step 8.4 — Enter result
```
POST http://localhost:8090/api/jobs/processing/1/result
Authorization: Bearer <LAB_TECH token>
Body:
{
  "testId": 1,
  "result": "{\"value\":5.6,\"unit\":\"mg/dL\"}",
  "enteredBy": 1
}
```
Expected: `200 OK` — "Result entered successfully"

Verify in MySQL:
```sql
SELECT * FROM lab_processing.results;
-- 1 row, status = ENTERED
```

### Step 8.5 — Test QC auto-flag (optional)
```
POST http://localhost:8090/api/jobs
Authorization: Bearer <LAB_TECH token>
Body: {"sampleId": 99, "testId": 1}
```
Note new job `id` (e.g. `2`), start it:
```
POST http://localhost:8090/api/jobs/2/start
Authorization: Bearer <LAB_TECH token>
```
Enter abnormal result (value > 10 triggers QC flag):
```
POST http://localhost:8090/api/jobs/processing/99/result
Authorization: Bearer <LAB_TECH token>
Body:
{
  "testId": 1,
  "result": "{\"value\":150.0,\"unit\":\"mg/dL\"}",
  "enteredBy": 1
}
```
Expected: lps console prints `EVENT: QCAlert → Job 2 flagged (value=150.0)` ✅
```sql
SELECT * FROM lab_processing.qc_records;
-- 1 row, status = FAILED
```

---

## Part 9 — KEY INTEGRATION TEST: Approve Result → Auto-Trigger Billing

### Step 9.1 — Approve result
```
PUT http://localhost:8090/api/jobs/processing/1/approve
Authorization: Bearer <ADMIN token>
```
Expected: `200 OK` — "Result approved successfully"

### Step 9.2 — Check lps console
```
Billing triggered for sampleId/orderId=1
```

### Step 9.3 — Check billing console
```
DEBUG ... JWT authenticated: user=admin@lab.com role=ADMIN
DEBUG ... testId=1 price=45.0
INFO  ... Invoice generated: INV-2026-0001 | orderId=1 | amount=45.00
```

### Step 9.4 — Verify in MySQL
```sql
SELECT id, invoice_number, order_id, amount, status FROM billing.invoices;
```
- `amount = 45.00` → ✅ Full chain confirmed: lps → billing → inventory
- `amount = 0.00`  → ❌ Feign fallback — check billing console for errors

---

## Part 10 — Payment

### Step 10.1 — Make payment
```
POST http://localhost:8090/payments
Authorization: Bearer <ADMIN token>
Body:
{
  "invoiceId": 1,
  "paymentMethod": "UPI",
  "amount": 45.00,
  "patientUsername": "patient@lab.com"
}
```
`paymentMethod` must be exactly: `UPI`, `CREDIT_CARD`, or `DEBIT_CARD`

Expected: `201 Created` with `"paymentStatus": "PAID"` and a `transactionId` ✅

### Step 10.2 — Test double payment (state machine)
```
POST http://localhost:8090/payments
Authorization: Bearer <ADMIN token>
Body: {"invoiceId":1,"paymentMethod":"CREDIT_CARD","amount":45.00,"patientUsername":"patient@lab.com"}
```
Expected: `422 Unprocessable Entity` — cannot pay an already PAID invoice ✅

### Step 10.3 — View payment history
```
GET http://localhost:8090/payments/1
Authorization: Bearer <ADMIN token>
```
Expected: list with `paymentStatus: PAID` ✅

```sql
SELECT * FROM billing.payments;
SELECT id, invoice_number, amount, status FROM billing.invoices;
-- invoice status = PAID
```

---

## Part 11 — Direct Billing Test (isolated, bypasses lps)

```
POST http://localhost:8090/billing/generate/9001
Authorization: Bearer <ADMIN token>
Body:
{
  "patientId": 1,
  "patientUsername": "patient@lab.com",
  "testIds": [1]
}
```
`orderId` is in the URL path (`9001`). Expected: `201 Created` with `amount: 45.00` ✅

---

## Part 12 — Notification Service

### Step 12.1 — Create a notification
```
POST http://localhost:8090/notification
Body:
{
  "username": "patient@lab.com",
  "message": "Your invoice has been generated",
  "type": "INVOICE_GENERATED"
}
```
No token required — open endpoint for inter-service calls.
Expected: `200 OK` — "Notification sent successfully!"

Note: field is `username` (JWT subject string), not `userId`. The `username` must match the JWT subject of the token used to retrieve notifications.

### Step 12.2 — View notifications
```
GET http://localhost:8090/notification
Authorization: Bearer <PATIENT token>
```
Expected: list containing the notification ✅

The GET queries by the logged-in user's JWT subject (`auth.getName()` = `"patient@lab.com"`), so it returns all notifications where `username = "patient@lab.com"`.

```sql
SELECT * FROM notification_db.notification;
-- username column should show "patient@lab.com"
```

> After a full flow (approve result → billing → payment), the notification table will automatically receive entries from billing-service's Feign call to Notification_service. The PATIENT can then see them via `GET /notification`.

---

## Part 13 — RBAC Quick Reference

All requests below go through `http://localhost:8090/...`

| Endpoint | PATIENT | LAB_TECH | ADMIN |
|---|---|---|---|
| `POST /auth/register` | ✅ open | ✅ | ✅ |
| `POST /auth/login` | ✅ open | ✅ | ✅ |
| `POST /patient/addProfile` | ✅ | ❌ 403 | ❌ 403 |
| `GET /patient/profile` | ✅ | ❌ 403 | ❌ 403 |
| `GET /tests/**` | ✅ | ✅ | ✅ |
| `POST /tests/**` | ❌ 403 | ❌ 403 | ✅ |
| `GET /inventory/**` | ✅ | ✅ | ✅ |
| `POST /inventory/adjust` | ❌ 403 | ✅ | ✅ |
| `POST /orders/addOrder` | ✅ | ✅ | ❌ 403 |
| `GET /orders/viewOrder/{id}` | ✅ | ✅ | ❌ 403 |
| `POST /orders/collectSample/{id}` | ❌ 403 | ❌ 403 | ✅ |
| `POST /orders/cancelOrder/{id}` | ✅ | ✅ | ❌ 403 |
| `POST /api/jobs` | ❌ 403 | ✅ | ❌ 403 |
| `POST /api/jobs/{id}/start` | ❌ 403 | ✅ | ❌ 403 |
| `POST /api/jobs/{id}/qc` | ❌ 403 | ✅ | ❌ 403 |
| `POST /api/jobs/{id}/complete` | ❌ 403 | ✅ | ❌ 403 |
| `POST /api/jobs/{id}/cancel` | ❌ 403 | ❌ 403 | ✅ |
| `PUT /api/jobs/processing/{id}/approve` | ❌ 403 | ❌ 403 | ✅ |
| `POST /billing/generate/{orderId}` | ❌ 403 | ✅ | ✅ |
| `GET /invoices/**` | ✅ | ✅ | ✅ |
| `POST /payments` | ✅ | ❌ 403 | ✅ |
| `GET /payments/{id}` | ✅ | ❌ 403 | ✅ |
| `POST /notification` | ✅ open | ✅ open | ✅ open |
| `GET /notification` | ✅ | ❌ 403 | ❌ 403 |
| `POST /notification/broadcast` | ❌ 403 | ❌ 403 | ✅ |

---

## Part 14 — Known Gaps

| Gap | Impact | Plan |
|---|---|---|
| lps uses `sampleId` as proxy for `orderId` in billing call | Invoice `orderId` = sampleId, not real order ID | Needs order-service lookup from P3 |
| lps passes `null` for `patientUsername` to billing | Billing skips notification after auto-triggered invoice | lps needs patient username from order-service |
| `POST /orders/collectSample` only permits ADMIN — plan says LAB_TECH should also collect | LAB_TECH gets 403 on sample collection | P2 to fix `@PreAuthorize` |

---

## Part 15 — Port & Service Reference

| Service | Port | Eureka Name | DB | Package |
|---|---|---|---|---|
| discovery-server | 8761 | — | — | `com.cognizant.server` |
| **config-server** | **8888** | `CONFIG-SERVER` | — | `com.medlab.config` |
| auth-service (P1) | 8081 | `USER-SERVICE` | `auth_db` | `com.cognizant.auth_service` |
| order-service (P2) | 8082 | `ORDER-SERVICE` | `medlab` | `com.medlab.order_service` |
| lps (P3) | 8083 | `LPS` | `lab_processing` | `com.lab_processing.lps` |
| inventory-service (P4) | 8084 | `INVENTORY-SERVICE` | `inventory_db` | `com.medlab.inventory` |
| billing-service (P5) | 8085 | `BILLING-SERVICE` | `billing` | `com.medlab.billing` |
| patient_service | 8086 | `PATIENT_SERVICE` | `patient_db` | `com.cognizant.patient_service` |
| Notification_service | 8087 | `NOTIFICATION_SERVICE` | `notification_db` | `com.cognizant.Notification_service` |
| **api-gateway** | **8090** | `API-GATEWAY` | — | `com.medlab.gateway` |

---

## Part 16 — JWT & Security Rules

| Rule | Value |
|---|---|
| JWT secret | `thisisverysecuresecretkeyforjwttokengenerationandvalidationteam5medlab` |
| JWT claim | `role` — single plain string e.g. `ADMIN`, `LAB_TECH`, `PATIENT` |
| Authority storage | `new SimpleGrantedAuthority(role)` — no `ROLE_` prefix in any service |
| Authority checking | Always `hasAuthority('X')` or `hasAnyAuthority('X','Y')` — never `hasRole()` |
| Gateway validation | `JwtAuthFilter` validates token before forwarding — 401 returned immediately for bad tokens |
| Token relay (Feign) | billing-service and lps both have interceptors that auto-forward JWT to downstream calls |
| Open endpoints | `/auth/register`, `/auth/login`, `/notification` (POST only), all Swagger/actuator paths |
| Token expiry | 1 hour — re-login if requests return 401 |

---

## Part 17 — How Config Server Works

Config Server uses the **native profile** — reads YAML files directly from `src/main/resources/config/` in its classpath. No Git repo needed for local development.

When a service starts it calls `http://localhost:8888/{service-name}/default`. Config Server responds with the **shared `application.yml` merged with the service-specific file** (e.g. `billing-service.yml`). Service-specific values override shared ones.

**What the shared `application.yml` provides to every service:**
- JWT secret (single source of truth)
- Eureka connection settings
- Common JPA/Hibernate settings
- Actuator exposure

**What each service-specific file provides:**
- Port number
- Database URL and credentials
- Service-specific springdoc/feign/logging config

Since all services already have `spring.config.import=optional:configserver:http://localhost:8888`, they will automatically pull from Config Server when it is running, and fall back to their local `application.properties`/`application.yaml` if Config Server is not available.