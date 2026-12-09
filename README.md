# 📚 AI 표지 생성 도서관리 시스템 — Backend

AI 표지 생성을 지원하는 도서관리시스템의 백엔드 서버입니다.
4차 Frontend 미니프로젝트의 json-server를 **Spring Boot + JPA + H2**로 교체하고,
회원가입·로그인(세션)을 추가해 **조회는 누구나, 등록은 로그인 사용자, 수정·삭제는 작성자 본인만** 할 수 있게 했습니다.
추가 기능으로 **리뷰, 별점, 목록 정렬, 회원 정보 수정·탈퇴**를 구현했습니다.

- Frontend: https://github.com/itstjddn/aivle-miniproj-4

---

## 1. 역할 분담 (R&R)

| 이름 | 팀 역할 | 개발 담당                                                                                                |
|---|---|----------------------------------------------------------------------------------------------------------|
| 장표권 | 조장, PM | CORS 설정(`WebConfig`), 전역 예외 처리(`GlobalExceptionHandler`), 회원 정보 수정·탈퇴, 브랜치 통합       |
| 김성우 | 타임키퍼, PPT | 프로젝트 생성, `BookService`, `BookController`, 트랜잭션, 리뷰 기능(백엔드·프론트)                       |
| 전소연 | 서기, 검토 | `Book` 엔티티, `BookRepository`, 로그인, 별점 남기기, 목록 정렬 기능 (백엔드, 프론트엔드) |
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
npm run dev               # http://localhost:5173
```

- OpenAI API 키는 `.env`가 아니라 도서 상세 화면의 "AI 표지 생성" 입력칸에 직접 넣습니다. (저장되지 않음)

- 백엔드를 먼저 실행합니다. 메모리 DB라서 서버를 재시작하면 데이터가 초기화됩니다.

---

## 4. ERD

```mermaid
erDiagram
    USERS ||--o{ BOOKS : "작성"
    USERS ||--o{ REVIEWS : "작성"
    BOOKS ||--o{ REVIEWS : "리뷰"
    USERS ||--o{ RATINGS : "별점"
    BOOKS ||--o{ RATINGS : "별점"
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
        DOUBLE rating_average "별점 평균, 기본 0.0"
        INT rating_count "별점 참여 인원, 기본 0"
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
    RATINGS {
        BIGINT id PK
        DOUBLE score "0.5 ~ 5.0, 0.5 단위"
        BIGINT user_id FK "별점 남긴 회원"
        BIGINT book_id FK "대상 도서"
    }
```

- `users` 1 : N `books` — 작성자 확인(수정·삭제 권한)과 작성자 닉네임 표시
- `users` 1 : N `reviews`, `books` 1 : N `reviews` — 리뷰 작성자 확인, 도서별 리뷰 목록
- `users` 1 : N `ratings`, `books` 1 : N `ratings` — 회원과 도서를 잇는 N : M 연결 테이블, `(user_id, book_id)` **UNIQUE** 제약으로 한 회원이 한 도서에 별점을 한 번만 남김
- `books.rating_average`, `books.rating_count` — 별점을 남기거나 취소할 때마다 `ratings` 기준으로 다시 계산해 저장 (목록 표시·별점순 정렬용)

---

## 5. API 명세

기본 URL `http://localhost:8080` · JSON · 인증은 세션 쿠키(`JSESSIONID`)

| 메서드 | URL | 설명 | 권한 | 성공 | 실패 |
|---|---|---|---|---|---|
| GET | `/books?sort=latest` | 도서 목록 (`latest` 최신순 / `oldest` 오래된순 / `title` 제목순 / `rating` 별점순) | 누구나 | 200 | - |
| GET | `/books/{id}` | 도서 상세 | 누구나 | 200 | 404 |
| POST | `/books` | 도서 등록 | 로그인 | 201 | 400, 401 |
| PATCH | `/books/{id}` | 도서 수정 / AI 표지 저장 (보낸 항목만) | 작성자 | 200 | 401, 403, 404 |
| DELETE | `/books/{id}` | 도서 삭제 (달린 리뷰·별점 함께 삭제) | 작성자 | 204 | 401, 403, 404 |
| GET | `/books/{bookId}/reviews` | 리뷰 목록 (최신순) | 누구나 | 200 | 404 |
| POST | `/books/{bookId}/reviews` | 리뷰 작성 | 로그인 | 201 | 400, 401, 404 |
| DELETE | `/reviews/{id}` | 리뷰 삭제 | 작성자 | 204 | 401, 403, 404 |
| PUT | `/books/{bookId}/rating` | 별점 남기기·수정 (없으면 생성, 있으면 점수 변경) | 로그인 | 200 | 400, 401, 404 |
| GET | `/books/{bookId}/rating/me` | 내가 남긴 별점 (안 남겼으면 `null`) | 로그인 | 200 | 401, 404 |
| DELETE | `/books/{bookId}/rating` | 내 별점 취소 | 로그인 | 200 | 401, 404 |
| POST | `/auth/signup` | 회원가입 | 누구나 | 201 | 400, 409 |
| POST | `/auth/login` | 로그인 | 누구나 | 200 | 401 |
| POST | `/auth/logout` | 로그아웃 | 누구나 | 204 | - |
| GET | `/auth/me` | 내 정보 (새로고침 시 로그인 복구) | 로그인 | 200 | 401 |
| PATCH | `/auth/me` | 회원 정보 수정 (닉네임, 새 비밀번호) | 로그인 | 200 | 400, 401 |
| DELETE | `/auth/me` | 회원 탈퇴 (비밀번호 확인, 작성한 책·리뷰·별점 함께 삭제) | 로그인 | 204 | 401 |

**요청 예시**

```json
// POST /books
{ "title": "어린 왕자", "content": "사막에 불시착한 비행사가 ..." }

// PATCH /books/1 (AI 표지 저장)
{ "coverImageUrl": "data:image/png;base64,..." }

// POST /books/1/reviews
{ "content": "다시 읽어도 좋은 책이에요." }

// PUT /books/1/rating
{ "score": 4.5 }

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
  "ratingAverage": 4.3, "ratingCount": 3,
  "createdAt": "2026-12-04", "updatedAt": "2026-12-04"
}

// Review
{ "id": 1, "content": "다시 읽어도 좋은 책이에요.", "authorId": 2, "authorNickname": "감자", "createdAt": "2026-12-08" }

// 별점 남기기·취소 (PUT / DELETE /books/1/rating) — 취소하면 myScore는 null
{ "ratingAverage": 4.5, "ratingCount": 4, "myScore": 4.5 }

// 내 별점 (GET /books/1/rating/me)
{ "myScore": 4.5 }
```

---

## 6. 주요 구현 내용

### 미션 2 — 환경설정 + 모든 계층 골격

**프로젝트 구조** — 계층별로 패키지를 나눔

```
src/main/java/com/aivle/bookapp
├── BookappApplication.java     # 실행 시작점
├── config/                     # 설정
│   ├── WebConfig.java          #   CORS (5173 → 8080 요청 허용)
│   └── PasswordConfig.java     #   BCrypt PasswordEncoder 등록
├── domain/                     # Entity (DB 테이블과 1:1)
│   ├── Book.java · User.java · Review.java · Rating.java
├── repository/                 # DB 접근 (JpaRepository 상속)
│   ├── BookRepository.java · UserRepository.java · ReviewRepository.java · RatingRepository.java
├── service/                    # 비즈니스 로직, @Transactional
│   ├── BookService.java · UserService.java · ReviewService.java · RatingService.java
├── controller/                 # API 엔드포인트 (요청·응답)
│   ├── BookController.java · AuthController.java · ReviewController.java · RatingController.java
└── exception/                  # 사용자 정의 예외 + GlobalExceptionHandler
src/main/resources
└── application.yaml            # 포트, H2, JPA 설정
```

```
요청 → Controller → Service → Repository → DB(H2)
         (URL·상태코드)  (검증·권한·트랜잭션)  (save·find·delete)
```

- 각 계층은 바로 아래 계층만 호출하고, 의존성은 `@RequiredArgsConstructor` **생성자 주입**으로 받음 (`@Autowired` 필드 주입과 달리 의존성이 `final`이라 바뀌지 않고, 빠지면 컴파일 단계에서 바로 알 수 있음)

**[Domain] Book Entity**

```java
@Entity
@Table(name = "books")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)          // id 자동 증가
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)          // 응답에만 포함, 요청의 id는 무시
    private Long id;

    @Column(nullable = false, length = 50)
    @NotBlank(message = "제목은 필수입니다.")
    @Size(max = 50, message = "50자 이하로 입력해주세요.")
    private String title;

    @Column(nullable = false, length = 1000)
    @NotBlank(message = "내용은 필수입니다.")
    @Size(max = 1000, message = "1000자 이하로 입력해주세요.")
    private String content;

    @Column(columnDefinition = "TEXT")                             // AI 표지(Data URL) 저장
    private String coverImageUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)                // 작성자 FK
    @JsonIgnore                                                    // 회원 정보(비밀번호 등)는 JSON에서 제외
    private User user;

    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Double ratingAverage = 0.0;                            // 별점 평균

    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Integer ratingCount = 0;                               // 별점 참여 인원

    @Column(nullable = false, updatable = false)
    @JsonFormat(pattern = "yyyy-MM-dd")                            // 저장은 시간까지, 응답은 날짜만
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime updatedAt;

    @PrePersist  void onCreate() { /* 등록일·수정일 기록, 별점 0.0점·0명으로 시작 */ }
    @PreUpdate   void onUpdate() { /* 수정일 갱신 */ }

    public Long getAuthorId()         { return user != null ? user.getId() : null; }        // 응답에 작성자 id
    public String getAuthorNickname() { return user != null ? user.getNickname() : null; }  // 응답에 작성자 닉네임
}
```

**[Repository] BookRepository**

```java
public interface BookRepository extends JpaRepository<Book, Long> {
    // save, findById, findAll, deleteById, existsById 등은 JpaRepository가 자동 제공
    void deleteByUser_Id(Long userId);   // 회원 탈퇴 시 그 회원의 책 삭제
}
```

**[Service] BookService 구조**

```java
@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository bookRepository;
    private final UserRepository userRepository;       // 등록 시 작성자 조회
    private final ReviewRepository reviewRepository;   // 도서 삭제 전 리뷰 삭제
    private final RatingRepository ratingRepository;   // 도서 삭제 전 별점 삭제

    public List<Book> findAll(String sort)                { ... }   // 목록 조회 (정렬)
    public Book findById(Long id)                         { ... }   // 상세 조회
    public Book create(Book book, Long userId)            { ... }   // 등록
    public Book update(Long id, Book book, Long userId)   { ... }   // 부분 수정
    public void delete(Long id, Long userId)              { ... }   // 삭제
}
```

**[Controller] BookController 구조**

```java
@RestController
@RequiredArgsConstructor
public class BookController {
    private final BookService bookService;

    @GetMapping("/books")         public List<Book> findAll(@RequestParam(defaultValue = "latest") String sort) { ... }
    @GetMapping("/books/{id}")    public Book findById(@PathVariable Long id) { ... }
    @PostMapping("/books")        public ResponseEntity<Book> create(@Valid @RequestBody Book book, HttpSession session) { ... }
    @PatchMapping("/books/{id}")  public Book update(@PathVariable Long id, @RequestBody Book book, HttpSession session) { ... }
    @DeleteMapping("/books/{id}") public ResponseEntity<Void> delete(@PathVariable Long id, HttpSession session) { ... }
}
```

**[통합] WebConfig (CORS)** — 프론트(5173)에서 백엔드(8080)로 요청할 수 있게 허용

```java
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins("http://localhost:5173", "http://localhost:5174")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)   // 세션 쿠키(JSESSIONID) 주고받기 허용
                .maxAge(3600);            // 사전 요청(OPTIONS) 결과 1시간 캐싱
    }
}
```

**[통합] application.yaml** — 서버·DB·JPA 설정

```yaml
server:
  port: 8080
spring:
  datasource:
    driver-class-name: org.h2.Driver
    url: jdbc:h2:mem:bookdb      # 메모리 DB (재시작하면 초기화)
    username: sa
    password: 1234
  h2:
    console:
      enabled: true
      path: /h2-console
  jpa:
    hibernate:
      ddl-auto: create           # 실행할 때마다 Entity 기준으로 테이블 생성
    show-sql: true               # 실행되는 SQL을 로그에 출력
```

**Git** — GitHub 저장소에서 기능별로 `feature/...`, `fix/...`, `docs/...` 브랜치를 만들어 PR로 `main`에 병합

### 미션 3 — Repository + Service + GET 2종

**Repository** — `BookRepository`의 기본 CRUD 메서드(`save`, `findById`, `findAll`) 동작 검증

- H2 콘솔(`http://localhost:8080/h2-console`)에서 `SELECT * FROM BOOKS`로 저장된 데이터 확인
- 서버 로그에서 `show-sql`로 출력되는 SQL(`insert`, `select`) 확인

**Service** — 목록·상세 조회

```java
@Transactional(readOnly = true)
public List<Book> findAll(String sort) { ... return bookRepository.findAll(order); }

@Transactional(readOnly = true)
public Book findById(Long id) {
    return bookRepository.findById(id)
            .orElseThrow(() -> new BookNotFoundException(id));   // 없으면 404
}
```

**Controller** — `GET /books`, `GET /books/{id}`

```java
@GetMapping("/books")
public List<Book> findAll(@RequestParam(defaultValue = "latest") String sort) {
    return bookService.findAll(sort);
}

@GetMapping("/books/{id}")
public Book findById(@PathVariable Long id) {
    return bookService.findById(id);
}
```

**통합** — Postman으로 두 GET 요청을 확인하고, 프론트는 Spring Boot(8080)로 요청

```js
// src/api/books.js
export const BASE_URL = 'http://localhost:8080/books';
```

- 다른 포트(5173 → 8080) 요청은 `WebConfig`의 CORS 설정으로 허용

### 미션 4 — POST / PATCH / DELETE + 검증

**Domain** — `Book` 엔티티의 입력 검증 어노테이션 (프론트 입력 제한과 같은 규칙)

| 필드 | 검증 | 실패 메시지 |
|---|---|---|
| `title` | `@NotBlank`, `@Size(max = 50)` | `제목은 필수입니다.` / `50자 이하로 입력해주세요.` |
| `content` | `@NotBlank`, `@Size(max = 1000)` | `내용은 필수입니다.` / `1000자 이하로 입력해주세요.` |

**Service** — 등록 / 부분 수정 / 삭제

| 메서드 | 내용 |
|---|---|
| `create(book, userId)` | 세션의 로그인 사용자를 작성자로 넣고 `save` |
| `update(id, book, userId)` | 기존 도서를 꺼내 **null이 아닌 값만** 반영 (제목·내용·표지 중 보낸 것만 수정) |
| `delete(id, userId)` | 없는 도서면 404, 작성자 확인 후 달린 리뷰·별점을 먼저 지우고 삭제 |

```java
// PATCH 부분 수정: 수정과 AI 표지 저장이 같은 PATCH를 쓰므로 들어온 값만 반영
Book saved = findById(id);
if (book.getTitle() != null)         saved.setTitle(book.getTitle());
if (book.getContent() != null)       saved.setContent(book.getContent());
if (book.getCoverImageUrl() != null) saved.setCoverImageUrl(book.getCoverImageUrl());
```

- PATCH는 `@Valid`를 쓰지 않으므로, 값이 들어온 경우 서비스에서 직접 검사 (빈 값·제목 50자·내용 1000자 초과 → 400)
- 등록일·수정일은 `@PrePersist`/`@PreUpdate`로 서버가 자동 기록

**Controller** — 상태 코드 200 / 201 / 204

| API | 상태 코드 | 구현 |
|---|---|---|
| `POST /books` | **201 Created** | `@Valid @RequestBody` → `ResponseEntity.status(HttpStatus.CREATED).body(...)` |
| `PATCH /books/{id}` | **200 OK** | 수정된 도서를 그대로 반환 |
| `DELETE /books/{id}` | **204 No Content** | `ResponseEntity.noContent().build()` (응답 본문 없음) |

```java
@PostMapping("/books")
public ResponseEntity<Book> create(@Valid @RequestBody Book book, HttpSession session) {
    Long userId = getLoginUserId(session);
    return ResponseEntity.status(HttpStatus.CREATED).body(bookService.create(book, userId));
}

@DeleteMapping("/books/{id}")
public ResponseEntity<Void> delete(@PathVariable Long id, HttpSession session) {
    bookService.delete(id, getLoginUserId(session));
    return ResponseEntity.noContent().build();
}
```

- `@Valid` 검증에 실패하면 `GlobalExceptionHandler`가 `{ "필드명": "검증 메시지" }`로 400 응답

**통합** — Postman과 React 화면 양쪽에서 등록·수정·삭제 확인

| 기능 | Postman | React 화면 |
|---|---|---|
| 등록 | `POST /books` → 201, 빈 제목이면 400 | 등록 폼 → 목록에 추가 |
| 수정 | `PATCH /books/{id}` → 200 | 수정 폼 → 상세 화면에 반영 |
| 삭제 | `DELETE /books/{id}` → 204 | 상세 화면 삭제 → 목록에서 제거 |

- 프론트는 등록 시 `title`, `content`만 전송 (날짜·작성자는 서버가 기록), 삭제는 204라서 `res.json()`을 호출하지 않음

### 미션 5 — 사용자 정의 예외 + `@Transactional`

**사용자 정의 예외** — `exception` 패키지에 `BookNotFoundException` 생성

```java
public class BookNotFoundException extends RuntimeException {
    public BookNotFoundException(Long id) {
        super("Book not found: id=" + id);
    }
}
```

- `RuntimeException`(언체크 예외)을 상속해서 `throws` 선언 없이 던질 수 있음

**상세 조회에 예외 발생 로직 추가** — 없는 id면 `null` 대신 예외를 던짐

```java
@Transactional(readOnly = true)
public Book findById(Long id) {
    return bookRepository.findById(id)                        // Optional<Book>
            .orElseThrow(() -> new BookNotFoundException(id));   // 비어 있으면 예외
}
```

- 수정·삭제도 먼저 `findById(id)`를 거치므로, 없는 도서를 수정·삭제해도 같은 예외(→ 404)로 처리됨

**`@Transactional` 적용**

| 구분 | 메서드 | 적용 |
|---|---|---|
| 조회 | `findAll(sort)`, `findById(id)` | `@Transactional(readOnly = true)` — 변경 감지를 생략해 가볍게 조회 |
| CUD | `create`, `update`, `delete` | `@Transactional` — 중간에 예외가 나면 전부 롤백 |

```java
@Transactional
public void delete(Long id, Long userId) {
    Book saved = findById(id);                 // 없으면 404
    // 작성자 확인 (아니면 403)
    reviewRepository.deleteByBook_Id(id);      // 1. 이 책의 리뷰
    ratingRepository.deleteByBook_Id(id);      // 2. 이 책의 별점
    bookRepository.deleteById(id);             // 3. 책
}   // 하나라도 실패하면 1~3 전부 취소
```

- 리뷰·별점·회원 서비스에도 같은 기준으로 적용했습니다. 전체 목록은 [8. 트랜잭션](#8-트랜잭션-transactional-적용-위치)에 정리했습니다.

### 미션 6 — 전역 예외 처리 (`@RestControllerAdvice`)

**전역 예외 처리 클래스** — 모든 Controller에서 올라온 예외를 `GlobalExceptionHandler` 한곳에서 처리

- 컨트롤러·서비스에는 try-catch 없이 예외만 던지고, 상태 코드와 응답 형식은 핸들러가 결정

**도서 없음 → 404 응답으로 정제**

```java
@ExceptionHandler(BookNotFoundException.class)
public ResponseEntity<?> handleBookNotFound(BookNotFoundException ex) {
    Map<String, String> body = new HashMap<>();
    body.put("message", ex.getMessage());
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
}
```

```json
// GET /books/99 → 404
{ "message": "Book not found: id=99" }
```

**검증 실패 → 400 응답으로 정제** — `@Valid` 실패 시 어느 필드가 왜 틀렸는지만 골라서 응답

```java
@ExceptionHandler(MethodArgumentNotValidException.class)
public ResponseEntity<?> handleValidationException(MethodArgumentNotValidException ex) {
    Map<String, String> errors = new HashMap<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
        errors.put(error.getField(), error.getDefaultMessage());
    }
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errors);
}
```

```json
// POST /books  { "title": "", "content": "" } → 400
{ "title": "제목은 필수입니다.", "content": "내용은 필수입니다." }
```

- PATCH처럼 `@Valid`를 거치지 않는 검사는 서비스에서 `ResponseStatusException(BAD_REQUEST, ...)`을 던지고, 핸들러가 `{ "message": ... }`로 같은 형식에 맞춤
- 로그인·권한·리뷰·별점 예외(401, 403, 409 등)도 같은 클래스에서 처리 → [7. 예외 처리](#7-예외-처리)

**Postman + React 화면에서 예외 시나리오 확인**

| 시나리오 | Postman | React 화면 |
|---|---|---|
| 없는 도서 조회 | `GET /books/99` → 404 + `message` | 없는 주소(`/books/99`) → "해당 도서를 찾을 수 없습니다." |
| 빈 제목·내용으로 등록 | `POST /books` → 400 + 필드별 메시지 | 등록 폼에서 먼저 막고, 서버 400이면 실패 알림 |
| 빈 제목으로 수정 | `PATCH /books/{id}` → 400 + `message` | 수정 실패 알림 |

- 전체 테스트 결과는 [9. 예외 상황 테스트 결과](#9-예외-상황-테스트-결과)에 정리했습니다.

### 미션 7 — AI 표지 생성 흐름

```
React (생성 버튼) → OpenAI 이미지 생성 → React (미리보기 → "사용") → PATCH /books/{id} → H2 (TEXT 컬럼)
```

| 단계 | 담당 | 내용 |
|---|---|---|
| 1. 이미지 생성 | Frontend | `POST https://api.openai.com/v1/images/generations` (`gpt-image-2`, 1024x1536) 직접 호출 (Frontend 미니프로젝트의 `openai.js` 재사용) |
| 2. 변환 | Frontend | 응답의 `b64_json`을 `data:image/png;base64,...` Data URL로 변환해 미리보기 |
| 3. 저장 요청 | Frontend | "사용"을 누르면 `PATCH /books/{id}` 본문에 `{ "coverImageUrl": "data:image/png;base64,..." }`만 전송 |
| 4. 저장 | Backend | 작성자 확인(401/403) 후 들어온 `coverImageUrl`만 반영, 제목·내용은 그대로 유지 |
| 5. 표시 | Frontend | 목록·상세의 `<img src={coverImageUrl}>`로 표시, 새로고침해도 서버 값으로 유지 |

- **PATCH 재사용**: 표지 저장 전용 API를 따로 만들지 않고, 도서 부분 수정 API(`PATCH /books/{id}`)로 처리
- **`coverImageUrl` 컬럼을 TEXT로 확장**: Data URL은 수십만~수백만 자라서 기본 `VARCHAR(255)`로는 저장되지 않음

```java
@Column(columnDefinition = "TEXT")
private String coverImageUrl;   // Data URL(base64) 저장, NULL 허용
```

- **API 키는 백엔드로 보내지 않음**: 사용자가 화면에서 입력한 키로 프론트가 OpenAI를 직접 호출하고, 백엔드는 완성된 이미지(Data URL)만 저장

| 위치 | 파일 |
|---|---|
| Backend | `domain/Book.java` (`coverImageUrl` TEXT), `service/BookService.java` (`update`), `controller/BookController.java` (`PATCH /books/{id}`) |
| Frontend | `src/api/openai.js` (`generateCover`), `src/components/CoverGenerator.jsx` (생성·미리보기·사용), `src/api/books.js` (`updateBook`) |

### 추가 기능

**로그인, 작성자 권한**
- 회원가입: 아이디 중복 확인(409) 후 비밀번호를 BCrypt로 해싱해 저장, 응답에서 비밀번호 제외
- 로그인: 성공하면 세션에 `userId` 저장, 로그아웃은 `session.invalidate()`
- 작성자는 요청 값이 아니라 **세션**에서 꺼내고, 수정·삭제 전에 본인인지 확인
- `Book`, `Review`의 `id`는 `@JsonProperty(access = READ_ONLY)`로 응답에만 나가고 요청으로는 받지 않음 (등록 요청에 `id`를 넣어 남의 글을 덮어쓰는 것 방지)

```java
Long userId = (Long) session.getAttribute("userId");
if (userId == null) throw new UnauthorizedException();          // 401

if (!userId.equals(saved.getUser().getId())) throw new ForbiddenException();  // 403
```

**리뷰**
- 도서 상세 화면 아래에서 리뷰 작성·조회·삭제 (로그인 시 작성, 본인 리뷰만 삭제)
- 작성자와 대상 도서는 요청 본문이 아니라 **세션과 URL**에서 정함
- 없는 도서의 리뷰 목록은 빈 배열이 아니라 404 (`existsById`로 먼저 확인)

**별점**
- 로그인한 회원이 도서마다 **1인 1회, 0.5 ~ 5점(0.5점 단위)**으로 별점을 남기고, 다시 남기면 점수가 바뀌며, 취소할 수 있음
- 별점은 리뷰와 별개인 `ratings` 테이블에 저장하고, `(user_id, book_id)` UNIQUE 제약으로 중복 저장을 DB에서도 막음
- 남기기·수정을 하나의 `PUT`으로 처리: 내 별점이 있으면 꺼내서 점수만 바꾸고, 없으면 새로 만듦
- 점수 검사: `null`이거나 0.5 미만·5 초과이거나 0.5 단위가 아니면(`score * 2`가 정수가 아니면) `InvalidRatingException` → 400
- 별점을 남기거나 취소할 때마다 평균(소수 첫째 자리 반올림)과 참여 인원을 다시 계산해 `Book`에 저장 → 목록 조회 때마다 계산하지 않고, 별점순 정렬도 `Book` 컬럼으로 바로 가능
- 평균·인원은 `@JsonProperty(access = READ_ONLY)`로 응답에만 나가고 요청으로는 바꿀 수 없음, 새 도서는 0.0점·0명으로 시작
- 도서를 삭제하면 그 도서의 별점도 함께 삭제 (리뷰와 같은 방식)

```java
Rating rating = ratingRepository.findByUser_IdAndBook_Id(userId, bookId)
        .orElseGet(() -> { /* 처음이면 새 Rating(user, book) */ });
rating.setScore(score);
ratingRepository.save(rating);

Double average = ratingRepository.findAverageByBook_Id(bookId);   // 별점이 없으면 null
book.setRatingAverage(average == null ? 0.0 : Math.round(average * 10) / 10.0);
        book.setRatingCount((int) ratingRepository.countByBook_Id(bookId));
```

- 프론트: 상세 화면 `RatingBox`에서 평균(0.1 단위 표시)과 참여 인원을 보여주고, 로그인하면 내 별점(0.5 단위)을 누르거나 취소, 비로그인이면 "로그인하고 별점 남기기" 버튼 / 목록 카드에 평균 별점 표시

**목록 정렬**
- `GET /books?sort=` 값에 따라 `Sort` 객체로 정렬 (기본 최신순, 같은 시간이면 id로 2차 정렬)
- 별점순(`rating`)은 평균이 높은 순 → 같으면 참여 인원이 많은 순 → id 순
- 같은 날 등록한 책도 순서가 정확하도록 등록·수정일을 `LocalDateTime`(시간까지)으로 저장하고, 응답은 `@JsonFormat(pattern = "yyyy-MM-dd")`로 날짜만 표시

**회원 정보 수정·탈퇴**
- 닉네임·새 비밀번호 수정 (비밀번호는 입력한 경우에만 BCrypt로 변경)
- 탈퇴 시 비밀번호를 다시 확인하고, 작성한 책·리뷰·별점을 함께 삭제한 뒤 세션 무효화 (별점이 빠진 다른 사람 책은 평균을 다시 계산)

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
| `InvalidRatingException` | 0.5 ~ 5점, 0.5점 단위가 아닌 별점 | 400 | `별점은 0.5점부터 5점까지 0.5점 단위로 입력해주세요.` |
| `ForbiddenException` | 작성자가 아닌 사용자의 수정·삭제 | 403 | 도서: `본인이 작성한 도서만 수정·삭제할 수 있습니다.`<br>리뷰: `본인이 작성한 리뷰만 삭제할 수 있습니다.` |

- `ForbiddenException`은 기본 생성자(도서용)와 메시지를 받는 생성자(리뷰용) 두 개를 둬서 상황에 맞는 문구를 보냅니다.

### 전역 예외 처리 클래스 (`GlobalExceptionHandler`)

`@RestControllerAdvice`로 모든 컨트롤러의 예외를 한곳에서 처리합니다.

| `@ExceptionHandler` | 상태 코드 | 응답 형식 |
|---|---|---|
| `BookNotFoundException`, `ReviewNotFoundException` | 404 | `{ "message": "..." }` |
| `MethodArgumentNotValidException` (`@Valid` 검증 실패) | 400 | `{ "필드명": "검증 메시지" }` |
| `InvalidRatingException` | 400 | `{ "message": "..." }` |
| `DuplicateUsernameException` | 409 | `{ "message": "..." }` |
| `LoginFailedException`, `UnauthorizedException` | 401 | `{ "message": "..." }` |
| `ForbiddenException` | 403 | `{ "message": "..." }` |
| `ResponseStatusException` (Spring 제공) | 예외에 담긴 코드 (400) | `{ "message": "..." }` |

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

- `ResponseStatusException`은 회원가입 비밀번호 길이, 회원 정보 수정, 도서 PATCH 검증 실패에서 사용합니다. 핸들러에서 `ex.getReason()`으로 문구만 꺼내 다른 예외와 같은 형식으로 응답합니다.
- 프론트는 응답의 `message`(또는 필드 메시지)를 그대로 화면에 띄웁니다.

---

## 8. 트랜잭션 (`@Transactional` 적용 위치)

서비스 계층에 적용했습니다. 조회는 `readOnly = true`로 변경 감지를 생략하고, 쓰기 작업은 중간에 예외가 나면 전체 롤백됩니다.

| 클래스 | 메서드 | 적용 | 비고 |
|---|---|---|---|
| `BookService` | `findAll(sort)`, `findById(id)` | `readOnly = true` | |
| | `create(book, userId)` | `@Transactional` | 작성자 조회 후 저장 |
| | `update(id, book, userId)` | `@Transactional` | 변경 감지(dirty checking)로 수정 반영 |
| | `delete(id, userId)` | `@Transactional` | **리뷰·별점 삭제 → 도서 삭제**를 하나로 묶음 |
| `ReviewService` | `findByBookId(bookId)` | `readOnly = true` | |
| | `create(bookId, review, userId)` | `@Transactional` | |
| | `delete(reviewId, userId)` | `@Transactional` | |
| `RatingService` | `findMyRating(userId, bookId)` | `readOnly = true` | |
| | `rate(userId, bookId, score)` | `@Transactional` | 별점 저장 + 도서 평균·인원 재계산을 하나로 묶음 |
| | `cancel(userId, bookId)` | `@Transactional` | 별점 삭제 + 도서 평균·인원 재계산을 하나로 묶음 |
| `UserService` | `login`, `findById` | `readOnly = true` | |
| | `signup` | `@Transactional` | 중복 확인 + 저장 |
| | `updateUser` | `@Transactional` | 변경 감지로 수정 반영 |
| | `deleteUser` | `@Transactional` | **별점 → 리뷰 → 내 책 → 회원** 순서로 삭제 후, 별점이 빠진 다른 사람 책의 평균 재계산 |

```java
@Transactional
public void deleteUser(Long id, String password) {
    // ... 비밀번호 확인 (틀리면 401, 아무것도 지우지 않음)
    List<Book> ratedBooks = ...;                 // 0. 이 회원이 별점을 준 다른 사람 책 (삭제 전에 미리 찾아둠)
    ratingRepository.deleteByUser_Id(id);        // 1-1. 이 회원이 남긴 별점
    ratingRepository.deleteByBook_User_Id(id);   // 1-2. 이 회원 책에 달린 다른 사람 별점
    reviewRepository.deleteByUser_Id(id);        // 2-1. 이 회원이 쓴 리뷰
    reviewRepository.deleteByBook_User_Id(id);   // 2-2. 이 회원 책에 달린 다른 사람 리뷰
    bookRepository.deleteByUser_Id(id);          // 3. 이 회원의 책
    userRepository.delete(user);                 // 4. 회원
    ratedBooks.forEach(ratingService::updateBookRating);   // 5. 별점이 빠진 책들의 평균·인원 재계산
}
```

- 외래키(FK) 때문에 **가리키는 쪽(별점·리뷰)부터 삭제**해야 하고, 여러 삭제를 한 트랜잭션으로 묶어 일부만 지워지는 상황을 막습니다.

---

## 9. 예외 상황 테스트 결과

서버를 실행해 각 상황을 요청으로 확인했습니다.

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
| | 빈 제목·51자 제목, 빈 내용·1001자 내용으로 수정 (PATCH) | 400 | ✅ |
| | 리뷰가 달린 도서 삭제 | 204 (리뷰 함께 삭제) | ✅ |
| 리뷰 | 로그인 없이 작성·삭제 | 401 | ✅ |
| | 빈 내용 / 200자 초과 | 400 | ✅ |
| | 없는 도서에 작성, 없는 도서의 리뷰 목록 | 404 | ✅ |
| | 없는 리뷰 삭제 | 404 | ✅ |
| | 다른 사람 리뷰 삭제 | 403 | ✅ |
| 별점 | 로그인 후 별점 남기기 | 200 (도서의 평균·인원 반영) | ✅ |
| 탈퇴 | 비밀번호 틀림 | 401 (데이터 유지) | ✅ |
| | 책·리뷰가 있는 회원 탈퇴 | 204 (책·리뷰 함께 삭제) | ✅ |
| | 다른 사람 책에 별점을 남긴 회원 탈퇴 | 204 (별점 삭제, 그 책의 평균·인원 재계산) | ✅ |

---

## 10. 트러블슈팅

| 문제 | 원인 | 해결 |
|---|---|---|
| 등록 요청에 `id`를 넣으면 남의 도서·리뷰를 덮어씀 (작성자까지 바뀜) | `save()`는 id가 있는 엔티티를 새로 만들지 않고 기존 행을 수정(merge)함 | `id`를 `@JsonProperty(access = READ_ONLY)`로 요청에서 받지 않음 |
| `?userId=2`로 다른 사람 이름으로 글 작성 가능 | 작성자 id를 요청 파라미터로 받음 | 작성자는 세션에서만 꺼내도록 변경 |
| 리뷰가 달린 도서 삭제, 책·리뷰가 있는 회원 탈퇴 시 500 | 삭제할 행을 다른 테이블이 FK로 가리키고 있음 | 같은 트랜잭션에서 가리키는 쪽부터 삭제 (리뷰 → 책 → 회원) |
| AI 표지를 저장하면 제목·내용이 사라짐 | PATCH로 받은 객체를 그대로 저장 | null이 아닌 값만 반영하는 부분 수정 |
| 빈 제목·내용으로 PATCH 하면 500 | PATCH는 `@Valid`를 거치지 않아 저장 시점의 엔티티 검증 예외가 처리되지 않음 | 서비스에서 값 검사 후 400, `ResponseStatusException` 핸들러로 `{ message }` 응답 |
