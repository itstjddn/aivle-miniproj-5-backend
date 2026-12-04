# 걷기가 서재 "작가의 산책" — Backend

AI 표지 생성을 지원하는 도서관리시스템의 백엔드 서버입니다.
4차 Frontend 미니프로젝트에서 사용한 json-server를 Spring Boot + JPA + H2로 교체합니다.
추가 기능으로 회원가입·로그인(세션)을 구현하여, **도서 조회는 누구나, 등록은 로그인 사용자, 수정·삭제는 작성자 본인만** 할 수 있도록 합니다.

- Frontend (4차 미니프로젝트): https://github.com/itstjddn/aivle-miniproj-4

---

## 1. 역할 분담 (R&R)

### 1-1. 팀 구성

| 이름 | 개발 담당 | 팀 역할 |
|---|---|---|
| 장표권 | PM · 통합 / 예외 처리 | 조장 |
| 김성우 | 백엔드 ① (데이터 계층) | PPT 제작자, 타임키퍼 |
| 전소연 | 백엔드 ② (API 계층) | 검토 담당자, 서기 |
| 김채민 | AI / Frontend 연동 | 발표자 |

### 1-2. 개발 담당 상세

| 담당 | 맡은 파일 / 작업 | 관련 미션 |
|---|---|---|
| PM · 통합 / 예외 처리 | `config/WebConfig` (CORS), `exception/GlobalExceptionHandler` (404, 400), 브랜치 통합 | M2, M6 |
| 백엔드 ① (데이터 계층) | 프로젝트 생성, `application.yaml`, `service/BookService`, `exception/BookNotFoundException`, `@Transactional` | M2, M3, M4, M5, M7 |
| 백엔드 ② (API 계층) | `domain/Book` (검증, 날짜 자동 기록), `repository/BookRepository`, `controller/BookController` (GET 2종, POST 201, PATCH, DELETE 204), `@Valid`, Postman 테스트 | M2, M3, M4 |
| AI / Frontend 연동 | 프론트 `BASE_URL` → `8080`, `deleteBook` 204 대응, OpenAI 표지 생성 → PATCH 연동, E2E 테스트 | M3, M7 |

### 1-3. 팀 역할

| 역할 | 하는 일 |
|---|---|
| 조장 | 일정과 작업 우선순위 결정, 최종 의사결정 |
| 타임키퍼 | 일차별 미션 진행 상황 점검, 마감 시간 관리 |
| 서기 | 회의 내용과 결정 사항 기록 |
| 검토 담당자 | PR 코드 리뷰 후 머지 |
| PPT 제작자 | 발표 자료 제작 |
| 발표자 | 최종 발표와 시연 |

### 1-4. 협업 규칙 (Git)

- `main`에는 직접 커밋하지 않고, 작업마다 브랜치를 만들어 PR로 합칩니다.
- 브랜치 이름: `feature/기능` (기능), `fix/내용` (수정), `docs/내용` (문서)
- 커밋 메시지: `feat:`, `fix:`, `docs:`, `chore:` 접두어 사용
- PR은 검토 담당자 리뷰 후 머지하고, 머지 후 각자 `main`을 업데이트합니다.
- 같은 파일을 여러 명이 고치지 않도록, 작업 전에 담당 파일을 공유합니다.

---

## 2. 기존 Frontend 미니프로젝트 분석

### 2-1. 구성

| 항목 | 내용 |
|---|---|
| 기술 스택 | React 19, Vite, MUI, react-router-dom, fetch |
| 실행 포트 | React `5173` (Vite 기본값), json-server `3000` |
| 데이터 | `db.json`의 `books` 배열 (json-server) |
| API 모듈 | `src/api/books.js` (도서 CRUD), `src/api/openai.js` (표지 생성) |
| API 키 | `.env`의 `VITE_OPENAI_API_KEY` (`.gitignore`로 제외) → **백엔드는 다루지 않음** |

### 2-2. db.json 데이터 구조

```json
{
  "id": "2",
  "title": "별을 세는 밤",
  "content": "도시의 불빛을 피해 시골 마을로 내려간 소녀가 ...",
  "createdAt": "2026-11-20",
  "updatedAt": "2026-11-20",
  "coverImageUrl": "data:image/png;base64,iVBORw0KGgo..."
}
```

- `coverImageUrl`은 표지가 있는 책에만 존재 (없을 수 있음)
- 날짜는 `YYYY-MM-DD` 문자열이며, 화면에 그대로 표시됨 (`BookList`, `BookDetail`)

### 2-3. fetch 호출 패턴 (`src/api/books.js`)

| 함수 | 메서드 / URL | 요청 본문 | 사용 위치 |
|---|---|---|---|
| `getBooks()` | `GET /books` | - | 목록 화면 |
| `getBook(id)` | `GET /books/{id}` | - | 상세 조회 |
| `createBook(book)` | `POST /books` | `{ title, content, createdAt, updatedAt }` | 신규 등록 |
| `updateBook(id, fields)` | `PATCH /books/{id}` | `{ title, content, updatedAt }` | 도서 수정 |
| `updateBook(id, fields)` | `PATCH /books/{id}` | `{ coverImageUrl, updatedAt }` | AI 표지 저장 (`CoverGenerator`) |
| `deleteBook(id)` | `DELETE /books/{id}` | - | 삭제 |

- 모든 함수는 `res.ok`만 확인하고, 실패하면 프론트 자체 메시지를 표시 → 에러 응답 본문 형식에는 의존하지 않음
- 수정과 AI 표지 저장이 **같은 PATCH**를 사용 → 백엔드는 "보낸 항목만 수정"으로 처리하면 됨

### 2-4. 프론트 유효성 검사 (`BookForm.jsx`)

| 필드 | 규칙 |
|---|---|
| title | 공백 금지, 최대 50자 |
| content | 공백 금지, 최대 1000자 |

→ 백엔드도 같은 규칙으로 검증 (`@NotBlank`, `@Size`)

### 2-5. Spring Boot로 교체할 때 확인 사항

| 구분 | 내용 | 대응 |
|---|---|---|
| 주소 | `BASE_URL = 'http://localhost:3000/books'` | `http://localhost:8080/books`로 변경 (프론트) |
| CORS | React(5173)와 Spring(8080)의 포트가 다름 | `WebConfig`에서 `http://localhost:5173` 허용 (백엔드) |
| DELETE | `deleteBook`이 `res.json()` 호출 → 204(본문 없음)이면 에러 | 프론트에서 `res.json()` 제거 |
| 날짜 | 프론트가 `createdAt`/`updatedAt`을 직접 만들어 보냄 | 서버가 저장·수정 시 자동 기록 (`LocalDate`, `YYYY-MM-DD` 유지) |
| 길이 | content 최대 1000자, 표지는 base64 (수십만 자) | `content` 길이 1000, `coverImageUrl`은 `@Column(columnDefinition = "TEXT")` |
| id | json-server는 `"1"`(문자열), Spring은 `1`(숫자) | 프론트가 `String(id)`로 비교하므로 변경 불필요 |
| 로그인 (추가 기능) | 세션 쿠키(`JSESSIONID`)를 주고받아야 함 | 프론트 모든 `fetch`에 `credentials: 'include'` 추가, 백엔드 CORS에 `allowCredentials(true)` 추가 |
| 권한 (추가 기능) | 비로그인 등록·수정·삭제 시 401, 남의 책 수정·삭제 시 403 | 프론트에서 401이면 로그인 화면으로 이동, 403이면 "본인이 작성한 도서만 수정할 수 있습니다" 안내 |

---

## 3. ERD

```mermaid
erDiagram
    USERS ||--o{ BOOKS : "작성"
    USERS {
        BIGINT id PK "자동 증가"
        VARCHAR(20) username UK "NOT NULL, 로그인 아이디"
        VARCHAR(100) password "NOT NULL, BCrypt 해시"
        VARCHAR(20) nickname "NOT NULL, 작성자 표시용"
        DATE created_at "NOT NULL, 서버 자동 기록"
    }
    BOOKS {
        BIGINT id PK "자동 증가"
        VARCHAR(50) title "NOT NULL"
        VARCHAR(1000) content "NOT NULL"
        TEXT cover_image_url "NULL 허용, base64 Data URL"
        BIGINT user_id FK "NOT NULL, 작성자"
        DATE created_at "NOT NULL, 서버 자동 기록"
        DATE updated_at "서버 자동 기록"
    }
```

- 관계: `users` 1 : N `books` (회원 1명은 도서를 여러 권 작성, 도서 1권의 작성자는 1명)
- 외래키 `books.user_id` → `users.id` (N 쪽인 `books`에 위치)
- 작성자 본인 확인(수정·삭제 권한)과 작성자 닉네임 표시에 사용

### 3-1. users

| 컬럼 | Java 필드 / 타입 | DB 타입 | 제약 | 근거 |
|---|---|---|---|---|
| id | `id` / `Long` | BIGINT | PK, IDENTITY | 세션에 로그인 사용자 식별값으로 저장 |
| username | `username` / `String` | VARCHAR(20) | NOT NULL, UNIQUE | 로그인 아이디, 중복 가입 방지 |
| password | `password` / `String` | VARCHAR(100) | NOT NULL | BCrypt 해시(약 60자) 저장, 원문 저장 금지 |
| nickname | `nickname` / `String` | VARCHAR(20) | NOT NULL | 도서 작성자 표시 |
| created_at | `createdAt` / `LocalDate` | DATE | NOT NULL | 가입일 |

### 3-2. books

| 컬럼 | Java 필드 / 타입 | DB 타입 | 제약 | 근거 |
|---|---|---|---|---|
| id | `id` / `Long` | BIGINT | PK, IDENTITY | 상세 조회, 수정, 삭제 |
| title | `title` / `String` | VARCHAR(50) | NOT NULL | 목록·상세 표시, 최대 50자 |
| content | `content` / `String` | VARCHAR(1000) | NOT NULL | 상세 본문, 최대 1000자 |
| cover_image_url | `coverImageUrl` / `String` | TEXT (`columnDefinition = "TEXT"`) | NULL 허용 | AI 표지 (base64 Data URL) |
| user_id | `user` / `User` (`@ManyToOne`) | BIGINT | FK, NOT NULL | 작성자 (권한 확인, 닉네임 표시) |
| created_at | `createdAt` / `LocalDate` | DATE | NOT NULL | 목록·상세 "등록일" |
| updated_at | `updatedAt` / `LocalDate` | DATE | | 상세 "수정일" |

- JPA가 카멜 표기(`coverImageUrl`)를 스네이크 표기(`cover_image_url`) 컬럼으로 만듦
- `created_at`, `updated_at`은 `@PrePersist`, `@PreUpdate`로 서버가 자동 기록

---

## 4. API 정의서

### 4-1. 기본 정보

| 항목 | 내용 |
|---|---|
| API 이름 | 걷기가 서재 도서 관리 API |
| 버전 | v1 |
| 기본 URL | `http://localhost:8080` |
| 데이터 형식 | JSON (`Content-Type: application/json`) |
| 인증 | 세션 쿠키(`JSESSIONID`), Spring Security 미사용 |
| 비밀번호 저장 | BCrypt 해시 (`spring-security-crypto`) |
| CORS 허용 | `http://localhost:5173`, `allowCredentials(true)` |

- OpenAI API 키는 프론트에서만 사용하며 백엔드는 다루지 않음

### 4-2. 응답 객체

#### Book

```json
{
  "id": 1,
  "title": "어린 왕자",
  "content": "사막에 불시착한 비행사가 ...",
  "coverImageUrl": "data:image/png;base64,...",
  "authorId": 1,
  "authorNickname": "말하는감자",
  "createdAt": "2026-12-04",
  "updatedAt": "2026-12-04"
}
```

- 작성자는 `authorId`, `authorNickname`만 응답 (회원 비밀번호 등 `User` 전체는 응답에 포함하지 않음)
- 프론트는 `authorId`와 로그인 사용자 `id`를 비교해 수정·삭제 버튼 표시 여부를 결정

#### User

```json
{ "id": 1, "username": "cutie", "nickname": "말하는감자" }
```

- `password`는 응답에 절대 포함하지 않음

### 4-3. 엔드포인트 요약

| No | 메서드 | URL | 설명 | 권한 | 성공 | 실패 |
|---|---|---|---|---|---|---|
| 1 | GET | `/books` | 도서 목록 조회 | 누구나 | 200 | - |
| 2 | GET | `/books/{id}` | 도서 상세 조회 | 누구나 | 200 | 404 |
| 3 | POST | `/books` | 신규 도서 등록 | 로그인 | 201 | 400, 401 |
| 4 | PATCH | `/books/{id}` | 도서 수정 / AI 표지 저장 (보낸 항목만) | 작성자 본인 | 200 | 400, 401, 403, 404 |
| 5 | DELETE | `/books/{id}` | 도서 삭제 | 작성자 본인 | 204 | 401, 403, 404 |
| 6 | POST | `/auth/signup` | 회원가입 | 누구나 | 201 | 400, 409 |
| 7 | POST | `/auth/login` | 로그인 (세션 생성) | 누구나 | 200 | 400, 401 |
| 8 | POST | `/auth/logout` | 로그아웃 (세션 삭제) | 누구나 | 204 | - |
| 9 | GET | `/auth/me` | 로그인 사용자 정보 조회 | 로그인 | 200 | 401 |

### 4-4. 상세 — 도서

#### 1) GET /books — 도서 목록 조회

- 권한: 누구나
- 응답 `200 OK`

```json
[
  { "id": 1, "title": "어린 왕자", "content": "...", "coverImageUrl": null, "authorId": 1, "authorNickname": "말하는감자", "createdAt": "2026-12-04", "updatedAt": "2026-12-04" },
  { "id": 2, "title": "별을 세는 밤", "content": "...", "coverImageUrl": "data:image/png;base64,...", "authorId": 2, "authorNickname": "성우", "createdAt": "2026-12-04", "updatedAt": "2026-12-04" }
]
```

#### 2) GET /books/{id} — 도서 상세 조회

- 권한: 누구나
- 경로 변수: `id` (Long)
- 응답 `200 OK`: Book 객체
- 응답 `404 Not Found`

```json
{ "message": "Book not found: id=99" }
```

#### 3) POST /books — 신규 도서 등록

- 권한: 로그인 사용자 (세션의 로그인 사용자가 작성자로 저장됨)
- 요청 본문

```json
{ "title": "어린 왕자", "content": "사막에 불시착한 비행사가 ..." }
```

| 필드 | 필수 | 규칙 |
|---|---|---|
| title | O | 공백 금지, 최대 50자 |
| content | O | 공백 금지, 최대 1000자 |

- `createdAt`, `updatedAt`은 서버가 자동 기록 (요청에 포함되어도 무시)
- 작성자는 요청 본문이 아닌 **세션**에서 결정 (요청에 작성자 정보를 보내도 무시)
- 응답 `201 Created`: 저장된 Book 객체 (`id`, `authorId`, `authorNickname` 포함)
- 응답 `400 Bad Request`: `{ "message": "제목은 필수입니다." }`
- 응답 `401 Unauthorized`: `{ "message": "로그인이 필요합니다." }`

#### 4) PATCH /books/{id} — 도서 수정 / AI 표지 저장

- 권한: 작성자 본인
- 보낸 항목만 수정하고, 보내지 않은 항목(null)은 기존 값 유지
- `updatedAt`은 서버가 자동 갱신
- 요청 예시 ① 도서 수정

```json
{ "title": "어린 왕자 (개정판)", "content": "수정된 내용 ..." }
```

- 요청 예시 ② AI 표지 저장

```json
{ "coverImageUrl": "data:image/png;base64,iVBORw0KGgo..." }
```

- 응답 `200 OK`: 수정된 Book 객체
- 응답 `401 Unauthorized`: `{ "message": "로그인이 필요합니다." }`
- 응답 `403 Forbidden`: `{ "message": "본인이 작성한 도서만 수정·삭제할 수 있습니다." }`
- 응답 `404 Not Found`: `{ "message": "Book not found: id=99" }`

#### 5) DELETE /books/{id} — 도서 삭제

- 권한: 작성자 본인
- 응답 `204 No Content` (본문 없음)
- 응답 `401 Unauthorized`, `403 Forbidden`, `404 Not Found` (형식은 PATCH와 동일)

### 4-5. 상세 — 인증

#### 6) POST /auth/signup — 회원가입

- 요청 본문

```json
{ "username": "cutie", "password": "password1234", "nickname": "말하는감자" }
```

| 필드 | 필수 | 규칙 |
|---|---|---|
| username | O | 공백 금지, 4~20자, 중복 불가 |
| password | O | 공백 금지, 8~20자 (BCrypt 해시로 저장) |
| nickname | O | 공백 금지, 최대 20자 |

- 응답 `201 Created`: User 객체
- 응답 `400 Bad Request`: `{ "message": "아이디는 4~20자로 입력해주세요." }`
- 응답 `409 Conflict`: `{ "message": "이미 사용 중인 아이디입니다." }`

#### 7) POST /auth/login — 로그인

- 요청 본문

```json
{ "username": "cutie", "password": "password1234" }
```

- 응답 `200 OK`: User 객체 + 세션 쿠키(`JSESSIONID`) 발급
- 응답 `401 Unauthorized`: `{ "message": "아이디 또는 비밀번호가 올바르지 않습니다." }`
  - 아이디와 비밀번호 중 어느 쪽이 틀렸는지 구분하지 않음

#### 8) POST /auth/logout — 로그아웃

- 세션 삭제 (`session.invalidate()`)
- 응답 `204 No Content`

#### 9) GET /auth/me — 로그인 사용자 정보 조회

- 새로고침 후 프론트가 로그인 상태를 복구하는 용도
- 응답 `200 OK`: User 객체
- 응답 `401 Unauthorized`: `{ "message": "로그인이 필요합니다." }`

### 4-6. 오류 응답 형식

| 상태 코드 | 상황 | 응답 예시 |
|---|---|---|
| 400 Bad Request | 필수 값 누락, 공백, 길이 초과 | `{ "message": "제목은 필수입니다." }` |
| 401 Unauthorized | 로그인 필요, 로그인 실패 | `{ "message": "로그인이 필요합니다." }` |
| 403 Forbidden | 작성자가 아닌 사용자의 수정·삭제 | `{ "message": "본인이 작성한 도서만 수정·삭제할 수 있습니다." }` |
| 404 Not Found | 없는 도서 id | `{ "message": "Book not found: id=99" }` |
| 409 Conflict | 아이디 중복 가입 | `{ "message": "이미 사용 중인 아이디입니다." }` |

### 4-7. 계층 간 약속 (Service 메서드)

Controller와 Service를 나눠 작업하기 위해 메서드 이름과 형태를 먼저 정합니다.
도서 등록·수정·삭제는 Controller가 세션에서 꺼낸 로그인 사용자 id(`loginUserId`)를 함께 넘깁니다.

```java
// BookService
List<Book> findAll();
Book findById(Long id);                               // 없으면 BookNotFoundException (404)
Book create(Book book, Long loginUserId);             // 로그인 사용자를 작성자로 저장
Book update(Long id, Book book, Long loginUserId);    // 작성자가 아니면 403, null이 아닌 항목만 수정
void delete(Long id, Long loginUserId);               // 작성자가 아니면 403

// UserService
User signup(String username, String password, String nickname); // 아이디 중복이면 409
User login(String username, String password);                   // 불일치면 401
User findById(Long id);
```

---

## 5. 1일차 진행 현황 (미션 1·2)

### 5-1. 미션 1 — 기획/설계

- [x] 기존 Frontend 미니프로젝트 분석 (2장)
- [x] ERD 작성 (3장) — 로그인 추가에 따라 `users` 테이블, `users` 1 : N `books` 관계 반영
- [x] API 정의서 작성 (4장) — 도서 5개 + 인증 4개
- [x] 팀 R&R 확정 (1장)

### 5-2. 미션 2 — 환경설정 + 골격

| 파일 | 상태 | 비고 |
|---|---|---|
| `build.gradle` | 완료 | Web, JPA, H2, H2 Console, Validation, Lombok |
| `application.yaml` | 완료 | 포트 8080, H2 콘솔 `/h2-console`, `ddl-auto: create` |
| `domain/Book` | 완료 | 검증, 날짜 자동 기록 포함. `user` 필드는 추가 예정 |
| `repository/BookRepository` | 완료 | `JpaRepository<Book, Long>` |
| `service/BookService` | 완료 | 4-7의 `loginUserId` 시그니처로 변경 예정 |
| `exception/BookNotFoundException` | 완료 | |
| `config/WebConfig` | 완료 | `PATCH` 허용, `allowCredentials(true)` 추가 예정 |
| `controller/BookController` | 진행 중 | |
| `domain/User`, `repository/UserRepository` | 예정 | |
| `service/UserService`, `controller/AuthController` | 예정 | |
| `config/LoginCheckInterceptor` | 예정 | 로그인 확인 (401) |

### 5-3. 설계 결정 사항

| 결정 | 선택 | 이유 |
|---|---|---|
| DTO 사용 | 사용 안 함 (Entity로 요청 수신) | 슬라이드 흐름과 동일, 4일 일정 고려 |
| 표지 컬럼 타입 | `columnDefinition = "TEXT"` | base64 Data URL이 수 MB에 달함 (기본 VARCHAR(255) 초과) |
| 인증 방식 | 세션 | 서버 1대, 프론트 처리 간단 (쿠키 자동 전송) |
| Spring Security | 사용 안 함, `spring-security-crypto`만 사용 | 설정 복잡도 대비 일정 부족, BCrypt 해싱만 필요 |
| 수정·삭제 권한 | 작성자 본인만 | `users` 1 : N `books`, 작성자 닉네임 표시 가능 |
