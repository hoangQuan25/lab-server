# my-bookmark — Backend Server (`lab-server`)

Backend RESTful API cho ứng dụng quản lý bookmark **`my-bookmark`**, xây dựng bằng **Java 21** và **Spring Boot**, xác thực qua **Amazon Cognito (JWT)**, lưu trữ dữ liệu trên **MySQL (Amazon RDS)** và lấy thông tin kết nối DB từ **AWS Secrets Manager**.

---

## Công nghệ sử dụng

- **Language & Runtime:** Java 21, Gradle
- **Framework:** Spring Boot 3.5.0 (Web, Validation, Data JPA, Security, OAuth2 Resource Server, Actuator)
- **AWS Integration:** Spring Cloud AWS 3.4.0 (`spring-cloud-aws-starter-secrets-manager`)
- **Database:** MySQL 8.0 (local & RDS), H2 MySQL mode (test)
- **Container & CI/CD:** Docker (multi-stage build), Docker Compose, GitHub Actions (OIDC -> ECR -> ECS Fargate)

---

## Cấu trúc thư mục

```text
lab-server/
├── .github/workflows/ci-cd.yml      # Pipeline test, build image ECR và deploy ECS
├── docker/mysql/init.sql            # Schema khởi tạo bảng bookmarks cho MySQL local
├── compose.yaml                     # Docker Compose chạy MySQL 8.0 local
├── Dockerfile                       # Multi-stage Docker image (JDK 21 -> JRE 21 Alpine)
├── build.gradle
└── src/
    ├── main/
    │   ├── java/com/lab/demo/
    │   │   ├── bookmark/            # Entity, Repository, Service, Controller, DTO, Validator
    │   │   ├── config/              # SecurityConfig (Cognito JWT, CORS), Properties
    │   │   └── exception/           # GlobalExceptionHandler & ApiErrorResponse
    │   └── resources/
    │       ├── application.yaml     # Cấu hình mặc định (local)
    │       ├── application-dev.yaml # Profile dev (Secrets Manager + CORS dev)
    │       └── application-prod.yaml# Profile prod (Secrets Manager + CORS prod)
    └── test/                        # Unit & integration tests (H2)
```

---

## API Endpoints

Tất cả các endpoint dưới `/api/v1/**` yêu cầu header `Authorization: Bearer <COGNITO_JWT>`. Backend tự động trích xuất claim `sub` từ JWT để cô lập dữ liệu theo từng user.

| Method | Endpoint | Auth | Mô tả |
| :--- | :--- | :--- | :--- |
| `GET` | `/actuator/health` | Public | Health check cho ALB / container |
| `GET` | `/api/v1/bookmarks` | JWT | Lấy danh sách bookmark của user (hỗ trợ `?tags=...&favorite=`) |
| `POST` | `/api/v1/bookmarks` | JWT | Tạo mới bookmark (`201 Created` + header `Location`) |
| `PUT` | `/api/v1/bookmarks/{id}` | JWT | Cập nhật bookmark thuộc user (`200 OK`) |
| `DELETE` | `/api/v1/bookmarks/{id}` | JWT | Xóa bookmark thuộc user (`204 No Content`) |

---

## Chạy ở môi trường Local

### Yêu cầu
- JDK 21
- Docker & Docker Compose (để chạy MySQL local)

### 1. Khởi động MySQL local

```bash
docker compose up -d
```

MySQL sẽ chạy ở `localhost:3306` với database `mybookmark`, user/password `mybookmark` / `mybookmark` và tự chạy script [docker/mysql/init.sql](./docker/mysql/init.sql).

### 2. Chạy ứng dụng

```bash
# Linux / macOS
./gradlew bootRun

# Windows
.\gradlew.bat bootRun
```

> Lưu ý: Ở profile mặc định (`default`), AWS Secrets Manager được tắt (`spring.cloud.aws.secretsmanager.enabled: false`). Để gọi các API `/api/v1/**` có xác thực thật, hãy truyền thêm `COGNITO_USER_POOL_ID` (hoặc `COGNITO_ISSUER_URI`).

### 3. Chạy test

Bộ test sử dụng H2 in-memory ở chế độ tương thích MySQL (`test` profile), không cần kết nối MySQL hay AWS:

```bash
# Linux / macOS
./gradlew test

# Windows
.\gradlew.bat test
```

---

## Cấu hình Profiles & AWS Secrets Manager

- **`dev` / `prod` profile** (`SPRING_PROFILES_ACTIVE=dev` hoặc `prod`):
  - Bật Spring Cloud AWS Secrets Manager và import secret `my-bookmark/{env}/db-credentials?prefix=db.`.
  - Secret JSON cần có định dạng:
    ```json
    {
      "username": "admin",
      "password": "your-password",
      "host": "my-bookmark-dev-mysql.xxxxxxxxxxxx.ap-northeast-1.rds.amazonaws.com",
      "port": 3306,
      "dbname": "mybookmark"
    }
    ```
  - Các trường được map sang `db.username`, `db.password`, `db.host`, `db.port`, `db.dbname` để cấu hình JDBC URL cho MySQL.

### Biến môi trường chính

| Biến môi trường | Mặc định | Mô tả |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | *(none)* | `dev` hoặc `prod` khi chạy trên AWS ECS |
| `SERVER_PORT` | `8080` | Cổng HTTP của ứng dụng |
| `AWS_REGION` | `ap-northeast-1` | AWS Region |
| `AWS_DB_SECRET_NAME` | `my-bookmark/{env}/db-credentials` | Tên/ARN secret DB trong Secrets Manager |
| `COGNITO_USER_POOL_ID` | `local-dev-pool` | ID của Cognito User Pool |
| `COGNITO_ISSUER_URI` | `https://cognito-idp.${AWS_REGION}.amazonaws.com/${COGNITO_USER_POOL_ID}` | Issuer URI của Cognito |
| `COGNITO_JWK_SET_URI` | `${COGNITO_ISSUER_URI}/.well-known/jwks.json` | JWK Set URI để verify chữ ký JWT |
| `COGNITO_APP_CLIENT_ID` | *(empty)* | Nếu cấu hình, kiểm tra thêm `client_id` / `aud` của token |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000` (local), theo env ở `dev`/`prod` | Danh sách origin được phép CORS |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL` | `localhost:3306/mybookmark` | Dùng khi chạy local không qua Secrets Manager |
| `JPA_DDL_AUTO` | `update` | Giá trị `spring.jpa.hibernate.ddl-auto` |

---

## Build Docker Image

```bash
docker build -t my-bookmark-server:latest .
docker run --rm -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=dev \
  -e AWS_REGION=ap-northeast-1 \
  -e COGNITO_USER_POOL_ID=ap-northeast-1_xxxxxxxxx \
  my-bookmark-server:latest
```

---

## CI/CD (GitHub Actions)

Workflow tại [.github/workflows/ci-cd.yml](./.github/workflows/ci-cd.yml):
- **Pull Request (`develop`, `master`):** Chạy `./gradlew test --no-daemon`.
- **Push lên `develop` hoặc `master`:**
  1. Chạy test.
  2. Assume IAM Role qua GitHub OIDC (`secrets.AWS_DEPLOY_ROLE_ARN` theo GitHub Environment `dev` / `prod`).
  3. Build & push Docker image lên Amazon ECR (`my-bookmark-{env}-server`).
  4. Force deploy ECS Service (`my-bookmark-{env}-server-svc`) trên cluster (`my-bookmark-{env}-cluster`) và chờ ổn định.
