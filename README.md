# 걷기가 서재 "작가의 산책" — Backend

AI 표지 생성을 지원하는 도서관리시스템의 백엔드 서버입니다.
4차 Frontend 미니프로젝트의 json-server를 **Spring Boot + JPA + H2**로 교체하고,
회원가입·로그인(세션)을 추가해 **조회는 누구나, 등록은 로그인 사용자, 수정·삭제는 작성자 본인만** 할 수 있게 했습니다.
추가 기능으로 **리뷰, 목록 정렬, 회원 정보 수정·탈퇴**를 구현했습니다.

- Frontend: https://github.com/itstjddn/aivle-miniproj-4

---

## 1. 역할 분담 (R&R)

| 이름 | 팀 역할 | 개발 담당                                                                                                |
|---|---|----------------------------------------------------------------------------------------------------------|
| 장표권 | 조장, PM | CORS 설정(`WebConfig`), 전역 예외 처리(`GlobalExceptionHandler`), 회원 정보 수정·탈퇴, 브랜치 통합       |
| 김성우 | 타임키퍼, PPT | 프로젝트 생성, `BookService`, `BookController`, 트랜잭션, 리뷰 기능(백엔드·프론트)                       |
| 전소연 | 서기, 검토 | `Book` 엔티티, `BookRepository`, 로그인 기능(`User`, `UserService`, `AuthController`, BCrypt), 목록 정렬 |
| 김채민 | 발표 | Frontend 연동(8080, DELETE 204), OpenAI 표지 생성 → PATCH 연동                                           |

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
    USERS ||--o{ REVIEWS : "작성"
    BOOKS ||--o{ REVIEWS : "리뷰"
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
        DATETIME created_at "응답은 날짜만"
        DATETIME updated_at "응답은 날짜만"
    }
    REVIEWS {
        BIGINT id PK
        VARCHAR(200) content "NOT NULL"
        BIGINT user_id FK "작성자"
        BIGINT book_id FK "대상 도서"
        DATE created_at
    }
```

- `users` 1 : N `books` — 작성자 확인(수정·삭제 권한)과 작성자 닉네임 표시
- `users` 1 : N `reviews`, `books` 1 : N `reviews` — 리뷰 작성자 확인, 도서별 리뷰 목록

---

## 5. API 명세

기본 URL `http://localhost:8080` · JSON · 인증은 세션 쿠키(`JSESSIONID`)

| 메서드 | URL | 설명 | 권한 | 성공 | 실패 |
|---|---|---|---|---|---|
| GET | `/books?sort=latest` | 도서 목록 (`latest` 최신순 / `oldest` 오래된순 / `title` 제목순) | 누구나 | 200 | - |
| GET | `/books/{id}` | 도서 상세 | 누구나 | 200 | 404 |
| POST | `/books` | 도서 등록 | 로그인 | 201 | 400, 401 |
| PATCH | `/books/{id}` | 도서 수정 / AI 표지 저장 (보낸 항목만) | 작성자 | 200 | 401, 403, 404 |
| DELETE | `/books/{id}` | 도서 삭제 (달린 리뷰 함께 삭제) | 작성자 | 204 | 401, 403, 404 |
| GET | `/books/{bookId}/reviews` | 리뷰 목록 (최신순) | 누구나 | 200 | 404 |
| POST | `/books/{bookId}/reviews` | 리뷰 작성 | 로그인 | 201 | 400, 401, 404 |
| DELETE | `/reviews/{id}` | 리뷰 삭제 | 작성자 | 204 | 401, 403, 404 |
| POST | `/auth/signup` | 회원가입 | 누구나 | 201 | 400, 409 |
| POST | `/auth/login` | 로그인 | 누구나 | 200 | 401 |
| POST | `/auth/logout` | 로그아웃 | 누구나 | 204 | - |
| GET | `/auth/me` | 내 정보 (새로고침 시 로그인 복구) | 로그인 | 200 | 401 |
| PATCH | `/auth/me` | 회원 정보 수정 (닉네임, 새 비밀번호) | 로그인 | 200 | 400, 401 |
| DELETE | `/auth/me` | 회원 탈퇴 (비밀번호 확인, 작성한 책·리뷰 함께 삭제) | 로그인 | 204 | 401 |

**요청 예시**

```json
// POST /books
{ "title": "어린 왕자", "content": "사막에 불시착한 비행사가 ..." }

// PATCH /books/1 (AI 표지 저장)
{ "coverImageUrl": "data:image/png;base64,..." }

// POST /books/1/reviews
{ "content": "다시 읽어도 좋은 책이에요." }

// POST /auth/signup
{ "username": "heythere", "password": "password1234", "nickname": "말하는감자" }

// DELETE /auth/me
{ "password": "password1234" }
```

**응답 예시**

```json
// Book
{
  "id": 1, "title": "어린 왕자", "content": "...", "coverImageUrl": null,
  "authorId": 1, "authorNickname": "말하는감자",
  "createdAt": "2026-12-04", "updatedAt": "2026-12-04"
}

// Review
{ "id": 1, "content": "다시 읽어도 좋은 책이에요.", "authorId": 2, "authorNickname": "감자", "createdAt": "2026-12-08" }
```

---

## 6. 주요 구현 내용

### 미션 5 — Spring Boot + JPA CRUD API

- **Entity**: `@NotBlank`, `@Size`로 프론트와 같은 검증 규칙 적용, `@PrePersist`/`@PreUpdate`로 날짜 자동 기록
- **Repository**: `JpaRepository<Book, Long>` 상속, 이름 규칙 메서드(`findByBook_IdOrderByIdDesc` 등)로 쿼리 자동 생성
- **Controller**: 등록 201(`ResponseEntity.status(CREATED)`), 삭제 204(`noContent()`), 등록 시 `@Valid`
- **PATCH 부분 수정**: 수정과 AI 표지 저장이 같은 PATCH를 쓰므로 들어온 값만 반영

```java
Book saved = findById(id);
if (book.getTitle() != null)         saved.setTitle(book.getTitle());
if (book.getContent() != null)       saved.setContent(book.getContent());
if (book.getCoverImageUrl() != null) saved.setCoverImageUrl(book.getCoverImageUrl());
```

- **AI 표지 저장**: 프론트가 OpenAI로 만든 표지(base64)를 `PATCH /books/{id}`로 전송 → `TEXT` 컬럼에 저장. API 키는 프론트 `.env`에만 있고 백엔드는 다루지 않음

### 미션 6 — 트랜잭션, 예외 처리

- 서비스 계층 메서드에 `@Transactional` 적용 (조회는 `readOnly = true`)
- 상황별 **사용자 정의 예외**를 던지고, **`GlobalExceptionHandler`**가 상태 코드 + JSON 메시지로 변환
- 컨트롤러에는 try-catch 없이 정상 흐름만 작성

자세한 내용은 [7. 예외 처리](#7-예외-처리), [8. 트랜잭션](#8-트랜잭션-transactional-적용-위치), [9. 예외 상황 테스트 결과](#9-예외-상황-테스트-결과)에 정리했습니다.

### 추가 기능

**로그인, 작성자 권한**
- 회원가입: 아이디 중복 확인(409) 후 비밀번호를 BCrypt로 해싱해 저장, 응답에서 비밀번호 제외
- 로그인: 성공하면 세션에 `userId` 저장, 로그아웃은 `session.invalidate()`
- 작성자는 요청 값이 아니라 **세션**에서 꺼내고, 수정·삭제 전에 본인인지 확인

```java
Long userId = (Long) session.getAttribute("userId");
if (userId == null) throw new UnauthorizedException();          // 401

if (!userId.equals(saved.getUser().getId())) throw new ForbiddenException();  // 403
```

**리뷰**
- 도서 상세 화면 아래에서 리뷰 작성·조회·삭제 (로그인 시 작성, 본인 리뷰만 삭제)
- 작성자와 대상 도서는 요청 본문이 아니라 **세션과 URL**에서 정함
- 없는 도서의 리뷰 목록은 빈 배열이 아니라 404 (`existsById`로 먼저 확인)

**목록 정렬**
- `GET /books?sort=` 값에 따라 `Sort` 객체로 정렬 (기본 최신순, 같은 시간이면 id로 2차 정렬)
- 같은 날 등록한 책도 순서가 정확하도록 등록·수정일을 `LocalDateTime`(시간까지)으로 저장하고, 응답은 `@JsonFormat(pattern = "yyyy-MM-dd")`로 날짜만 표시

**회원 정보 수정·탈퇴**
- 닉네임·새 비밀번호 수정 (비밀번호는 입력한 경우에만 BCrypt로 변경)
- 탈퇴 시 비밀번호를 다시 확인하고, 작성한 책·리뷰를 함께 삭제한 뒤 세션 무효화

---

## 7. 예외 처리

### 사용자 정의 예외 클래스 (`exception` 패키지)

모두 `RuntimeException`을 상속합니다.

| 예외 클래스 | 발생 상황 | 상태 코드 | 메시지 |
|---|---|---|---|
| `BookNotFoundException` | 없는 도서 조회·수정·삭제, 없는 도서에 리뷰 | 404 | `Book not found: id=99` |
| `ReviewNotFoundException` | 없는 리뷰 삭제 | 404 | `리뷰를 찾을 수 없습니다. id=99` |
| `DuplicateUsernameException` | 이미 있는 아이디로 회원가입 | 409 | `이미 사용 중인 아이디입니다: heythere` |
| `LoginFailedException` | 아이디·비밀번호 불일치, 탈퇴 시 비밀번호 불일치 | 401 | `아이디 또는 비밀번호가 일치하지 않습니다.` |
| `UnauthorizedException` | 로그인 없이 등록·수정·삭제, 리뷰 작성 등 | 401 | `로그인이 필요합니다.` |
| `ForbiddenException` | 작성자가 아닌 사용자의 수정·삭제 | 403 | 도서: `본인이 작성한 도서만 수정·삭제할 수 있습니다.`<br>리뷰: `본인이 작성한 리뷰만 삭제할 수 있습니다.` |

- `ForbiddenException`은 기본 생성자(도서용)와 메시지를 받는 생성자(리뷰용) 두 개를 둬서 상황에 맞는 문구를 보냅니다.

### 전역 예외 처리 클래스 (`GlobalExceptionHandler`)

`@RestControllerAdvice`로 모든 컨트롤러의 예외를 한곳에서 처리합니다.

| `@ExceptionHandler` | 상태 코드 | 응답 형식 |
|---|---|---|
| `BookNotFoundException`, `ReviewNotFoundException` | 404 | `{ "message": "..." }` |
| `MethodArgumentNotValidException` (`@Valid` 검증 실패) | 400 | `{ "필드명": "검증 메시지" }` |
| `DuplicateUsernameException` | 409 | `{ "message": "..." }` |
| `LoginFailedException`, `UnauthorizedException` | 401 | `{ "message": "..." }` |
| `ForbiddenException` | 403 | `{ "message": "..." }` |

```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<?> handleForbidden(ForbiddenException ex) {
        Map<String, String> body = new HashMap<>();
        body.put("message", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);   // 403
    }
    // ... 예외 종류별 핸들러
}
```

- 프론트는 응답의 `message`(또는 필드 메시지)를 그대로 화면에 띄웁니다.

---

## 8. 트랜잭션 (`@Transactional` 적용 위치)

서비스 계층에 적용했습니다. 조회는 `readOnly = true`로 변경 감지를 생략하고, 쓰기 작업은 중간에 예외가 나면 전체 롤백됩니다.

| 클래스 | 메서드 | 적용 | 비고 |
|---|---|---|---|
| `BookService` | `findAll(sort)`, `findById(id)` | `readOnly = true` | |
| | `create(book, userId)` | `@Transactional` | 작성자 조회 후 저장 |
| | `update(id, book, userId)` | `@Transactional` | 변경 감지(dirty checking)로 수정 반영 |
| | `delete(id, userId)` | `@Transactional` | **리뷰 삭제 → 도서 삭제**를 하나로 묶음 |
| `ReviewService` | `findByBookId(bookId)` | `readOnly = true` | |
| | `create(bookId, review, userId)` | `@Transactional` | |
| | `delete(reviewId, userId)` | `@Transactional` | |
| `UserService` | `login`, `findById` | `readOnly = true` | |
| | `signup` | `@Transactional` | 중복 확인 + 저장 |
| | `updateUser` | `@Transactional` | 변경 감지로 수정 반영 |
| | `deleteUser` | `@Transactional` | **작성 리뷰 → 내 책의 리뷰 → 내 책 → 회원** 순서로 삭제 |

```java
@Transactional
public void deleteUser(Long id, String password) {
    // ... 비밀번호 확인 (틀리면 401, 아무것도 지우지 않음)
    reviewRepository.deleteByUser_Id(id);       // 1. 이 회원이 쓴 리뷰
    reviewRepository.deleteByBook_User_Id(id);  // 2. 이 회원 책에 달린 다른 사람 리뷰
    bookRepository.deleteByUser_Id(id);         // 3. 이 회원의 책
    userRepository.delete(user);                // 4. 회원
}
```

- 외래키(FK) 때문에 **가리키는 쪽(리뷰)부터 삭제**해야 하고, 여러 삭제를 한 트랜잭션으로 묶어 일부만 지워지는 상황을 막습니다.

---

## 9. 예외 상황 테스트 결과

서버를 실행해 각 상황을 요청으로 확인했습니다. **52개 항목 모두 기대한 상태 코드로 응답**했습니다.

| 구분 | 상황 | 기대 | 결과 |
|---|---|---|---|
| 회원 | 중복 아이디로 가입 | 409 | ✅ |
| | 형식에 맞지 않는 가입 (아이디 1자, 닉네임 빈칸) | 400 | ✅ |
| | 비밀번호 틀림 / 없는 아이디로 로그인 | 401 | ✅ |
| | 로그인 없이 `/auth/me`, 회원 정보 수정 | 401 | ✅ |
| | 로그아웃 후 `/auth/me` | 401 | ✅ |
| 도서 | 로그인 없이 등록·수정·삭제 | 401 | ✅ |
| | 제목·내용 빈칸으로 등록 | 400 | ✅ |
| | 없는 도서 조회·수정·삭제 | 404 | ✅ |
| | 다른 사람 도서 수정·삭제 | 403 | ✅ |
| | 리뷰가 달린 도서 삭제 | 204 (리뷰 함께 삭제) | ✅ |
| | 정렬 값이 잘못된 경우 (`?sort=zzz`) | 200 (기본 최신순) | ✅ |
| 리뷰 | 로그인 없이 작성·삭제 | 401 | ✅ |
| | 빈 내용 / 200자 초과 | 400 | ✅ |
| | 없는 도서에 작성, 없는 도서의 리뷰 목록 | 404 | ✅ |
| | 없는 리뷰 삭제 | 404 | ✅ |
| | 다른 사람 리뷰 삭제 | 403 | ✅ |
| 탈퇴 | 비밀번호 틀림 | 401 (데이터 유지) | ✅ |
| | 로그인 없이 탈퇴 | 401 | ✅ |
| | 책·리뷰가 있는 회원 탈퇴 | 204 (책·리뷰 함께 삭제) | ✅ |

---

## 10. 트러블슈팅

| 문제 | 원인 | 해결 |
|---|---|---|
| 비로그인 요청이 401이 아니라 500으로 응답 | 새로 만든 예외가 `GlobalExceptionHandler`에 등록되지 않음 | 401/403 핸들러 추가 |
| `?userId=2`로 다른 사람 이름으로 글 작성 가능 | 작성자 id를 요청 파라미터로 받음 | 작성자는 세션에서만 꺼내도록 변경 |
| 표지 저장 시 제목·내용이 사라짐 | PATCH로 받은 객체를 그대로 저장 | null이 아닌 값만 반영하는 부분 수정 |
| 리뷰가 달린 도서 삭제 시 500 | 리뷰가 FK로 도서를 가리키는 상태에서 도서만 삭제 | 같은 트랜잭션에서 리뷰를 먼저 삭제 |
| 책·리뷰가 있는 회원 탈퇴 시 500 | 회원을 가리키는 책·리뷰가 남아 FK 위반 | 리뷰 → 책 → 회원 순서로 삭제 |
| 브랜치 병합 후 서버가 실행되지 않음 | 충돌 해결 중 정렬 코드 일부가 이전 버전으로 돌아감 | 누락된 `sort` 파라미터 복구, 병합 후 실행 확인 |
