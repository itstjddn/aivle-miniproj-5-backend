# 걷기가 서재 "작가의 산책" — Backend

AI 표지 생성을 지원하는 도서관리시스템의 백엔드 서버입니다.
4차 Frontend 미니프로젝트의 json-server를 **Spring Boot + JPA + H2**로 교체하고,
회원가입·로그인(세션)을 추가해 **조회는 누구나, 등록은 로그인 사용자, 수정·삭제는 작성자 본인만** 할 수 있게 했습니다.

- Frontend: https://github.com/itstjddn/aivle-miniproj-4

---

## 1. 역할 분담 (R&R)

| 이름 | 팀 역할 | 개발 담당 |
|---|---|---|
| 장표권 | 조장, PM | CORS 설정(`WebConfig`), 전역 예외 처리(`GlobalExceptionHandler`), 브랜치 통합 |
| 김성우 | 타임키퍼, PPT | 프로젝트 생성, `BookService`, `BookController`, 트랜잭션 |
| 전소연 | 서기, 검토 | `Book` 엔티티, `BookRepository`, 로그인 기능(`User`, `UserService`, `AuthController`, BCrypt) |
| 김채민 | 발표 | Frontend 연동(8080, DELETE 204), OpenAI 표지 생성 → PATCH 연동 |

---

## 2. 기술 스택

| 구분 | 기술 |
|---|---|
| Backend | Java 17, Spring Boot 4.2, Spring Data JPA, Bean Validation, Lombok |
| DB | H2 (메모리 DB) |
| 인증 | HttpSession (세션 쿠키), BCrypt (`spring-security-crypto`) |
| Frontend | React 19, Vite, MUI, react-router-dom |
| AI | OpenAI 이미지 생성 API (프론트에서 호출) |

---

## 3. 실행 방법

**Backend**
1. IntelliJ에서 프로젝트를 열고 `BookappApplication` 실행 (JDK 17)
2. `http://localhost:8080` 에서 동작
3. H2 Console: `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:bookdb`, `sa` / `1234`)

**Frontend**
```bash
npm install
cp .env.example .env      # VITE_OPENAI_API_KEY 입력
npm run dev               # http://localhost:5173
```

- 백엔드를 먼저 실행합니다. 메모리 DB라서 서버를 재시작하면 데이터가 초기화됩니다.

---

## 4. ERD

```mermaid
erDiagram
    USERS ||--o{ BOOKS : "작성"
    USERS {
        BIGINT id PK
        VARCHAR(20) username UK "로그인 아이디"
        VARCHAR(100) password "BCrypt 해시"
        VARCHAR(20) nickname
        DATE created_at
    }
    BOOKS {
        BIGINT id PK
        VARCHAR(50) title "NOT NULL"
        VARCHAR(1000) content "NOT NULL"
        TEXT cover_image_url "base64 표지, NULL 허용"
        BIGINT user_id FK "작성자"
        DATE created_at
        DATE updated_at
    }
```

- `users` 1 : N `books` — 작성자 확인(수정·삭제 권한)과 작성자 닉네임 표시에 사용

---

## 5. API 명세

기본 URL `http://localhost:8080` · JSON · 인증은 세션 쿠키(`JSESSIONID`)

| 메서드 | URL | 설명 | 권한 | 성공 | 실패 |
|---|---|---|---|---|---|
| GET | `/books` | 도서 목록 | 누구나 | 200 | - |
| GET | `/books/{id}` | 도서 상세 | 누구나 | 200 | 404 |
| POST | `/books` | 도서 등록 | 로그인 | 201 | 400, 401 |
| PATCH | `/books/{id}` | 도서 수정 / AI 표지 저장 (보낸 항목만) | 작성자 | 200 | 401, 403, 404 |
| DELETE | `/books/{id}` | 도서 삭제 | 작성자 | 204 | 401, 403, 404 |
| POST | `/auth/signup` | 회원가입 | 누구나 | 201 | 400, 409 |
| POST | `/auth/login` | 로그인 | 누구나 | 200 | 401 |
| POST | `/auth/logout` | 로그아웃 | 누구나 | 204 | - |
| GET | `/auth/me` | 내 정보 (새로고침 시 로그인 복구) | 로그인 | 200 | 401 |

**요청 예시**

```json
// POST /books
{ "title": "어린 왕자", "content": "사막에 불시착한 비행사가 ..." }

// PATCH /books/1 (AI 표지 저장)
{ "coverImageUrl": "data:image/png;base64,..." }

// POST /auth/signup
{ "username": "heythere", "password": "password1234", "nickname": "말하는감자" }
```

**Book 응답**

```json
{
  "id": 1, "title": "어린 왕자", "content": "...", "coverImageUrl": null,
  "authorId": 1, "authorNickname": "말하는감자",
  "createdAt": "2026-12-04", "updatedAt": "2026-12-04"
}
```

**오류 응답**

| 코드 | 상황 | 예시 |
|---|---|---|
| 400 | 입력값 검증 실패 | `{ "title": "제목은 필수입니다." }` |
| 401 | 로그인 필요 / 로그인 실패 | `{ "message": "로그인이 필요합니다." }` |
| 403 | 작성자가 아닌 사용자의 수정·삭제 | `{ "message": "본인이 작성한 도서만 수정·삭제할 수 있습니다." }` |
| 404 | 없는 도서 | `{ "message": "Book not found: id=99" }` |
| 409 | 아이디 중복 | `{ "message": "이미 사용 중인 아이디입니다: heythere" }` |

---

## 6. 구현 내용

### CRUD API

- **Entity**: `@NotBlank`, `@Size`로 프론트와 같은 검증 규칙 적용, `@PrePersist`/`@PreUpdate`로 날짜 자동 기록
- **Repository**: `JpaRepository<Book, Long>` 상속
- **Controller**: 등록 201(`ResponseEntity.status(CREATED)`), 삭제 204(`noContent()`), 등록 시 `@Valid`
- **PATCH 부분 수정**: 수정과 AI 표지 저장이 같은 PATCH를 쓰므로 들어온 값만 반영

```java
Book saved = findById(id);
if (book.getTitle() != null)         saved.setTitle(book.getTitle());
if (book.getContent() != null)       saved.setContent(book.getContent());
if (book.getCoverImageUrl() != null) saved.setCoverImageUrl(book.getCoverImageUrl());
```

### 트랜잭션, 예외 처리

- 조회는 `@Transactional(readOnly = true)`, 등록·수정·삭제는 `@Transactional`
- 없는 도서는 `orElseThrow(() -> new BookNotFoundException(id))`
- `@RestControllerAdvice`(`GlobalExceptionHandler`)에서 예외를 상태 코드 + JSON 메시지로 변환 (400, 401, 403, 404, 409)

### AI 표지 저장

- 프론트가 OpenAI로 만든 표지(base64)를 `PATCH /books/{id}`로 전송 → 표지만 저장
- base64 문자열이 길어서 `coverImageUrl`은 `TEXT` 컬럼
- OpenAI API 키는 프론트 `.env`에만 있고 백엔드는 다루지 않음

### 추가 기능 — 로그인, 작성자 권한

- 회원가입: 아이디 중복 확인(409) 후 비밀번호를 BCrypt로 해싱해 저장, 응답에서 비밀번호 제외
- 로그인: 성공하면 세션에 `userId` 저장, 로그아웃은 `session.invalidate()`
- 작성자는 요청 값이 아니라 **세션**에서 꺼내고, 수정·삭제 전에 본인인지 확인

```java
Long userId = (Long) session.getAttribute("userId");
if (userId == null) throw new UnauthorizedException();          // 401

if (!userId.equals(saved.getUser().getId())) throw new ForbiddenException();  // 403
```

---

## 7. 트러블슈팅

| 문제 | 원인 | 해결 |
|---|---|---|
| 비로그인 요청이 401이 아니라 500으로 응답 | 새로 만든 예외가 `GlobalExceptionHandler`에 등록되지 않음 | 401/403 핸들러 추가 |
| `?userId=2`로 다른 사람 이름으로 글 작성 가능 | 작성자 id를 요청 파라미터로 받음 | 작성자는 세션에서만 꺼내도록 변경 |
| 표지 저장 시 제목·내용이 사라짐 | PATCH로 받은 객체를 그대로 저장 | null이 아닌 값만 반영하는 부분 수정 |
