# 걷기가 서재 "작가의 산책" — Backend

AI 표지 생성을 지원하는 도서관리시스템의 백엔드 서버입니다.
4차 Frontend 미니프로젝트에서 사용한 json-server를 Spring Boot + JPA + H2로 교체합니다.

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
| 길이 | content 최대 1000자, 표지는 base64 (수십만 자) | `content` 길이 1000, `coverImageUrl`은 `@Lob` |
| id | json-server는 `"1"`(문자열), Spring은 `1`(숫자) | 프론트가 `String(id)`로 비교하므로 변경 불필요 |

---

## 3. ERD

```mermaid
erDiagram
    BOOKS {
        BIGINT id PK "자동 증가"
        VARCHAR(50) title "NOT NULL"
        VARCHAR(1000) content "NOT NULL"
        CLOB cover_image_url "NULL 허용, base64 Data URL"
        DATE created_at "NOT NULL, 서버 자동 기록"
        DATE updated_at "서버 자동 기록"
    }
```

| 컬럼 | Java 필드 / 타입 | DB 타입 | 제약 | 근거 |
|---|---|---|---|---|
| id | `id` / `Long` | BIGINT | PK, IDENTITY | 상세 조회, 수정, 삭제 |
| title | `title` / `String` | VARCHAR(50) | NOT NULL | 목록·상세 표시, 최대 50자 |
| content | `content` / `String` | VARCHAR(1000) | NOT NULL | 상세 본문, 최대 1000자 |
| cover_image_url | `coverImageUrl` / `String` | CLOB (`@Lob`) | NULL 허용 | AI 표지 (base64 Data URL) |
| created_at | `createdAt` / `LocalDate` | DATE | NOT NULL | 목록·상세 "등록일" |
| updated_at | `updatedAt` / `LocalDate` | DATE | | 상세 "수정일" |

- 테이블은 `books` 하나 (회원·인증 기능 없음)
- JPA가 카멜 표기(`coverImageUrl`)를 스네이크 표기(`cover_image_url`) 컬럼으로 만듦

---

## 4. API 정의서

### 4-1. 기본 정보

| 항목 | 내용 |
|---|---|
| API 이름 | 걷기가 서재 도서 관리 API |
| 버전 | v1 |
| 기본 URL | `http://localhost:8080` |
| 데이터 형식 | JSON (`Content-Type: application/json`) |
| 인증 | 없음 (OpenAI API 키는 프론트에서만 사용) |
| CORS 허용 | `http://localhost:5173` |

### 4-2. Book 응답 객체

```json
{
  "id": 1,
  "title": "어린 왕자",
  "content": "사막에 불시착한 비행사가 ...",
  "coverImageUrl": "data:image/png;base64,...",
  "createdAt": "2026-12-04",
  "updatedAt": "2026-12-04"
}
```

### 4-3. 엔드포인트 요약

| No | 메서드 | URL | 설명 | 성공 | 실패 |
|---|---|---|---|---|---|
| 1 | GET | `/books` | 도서 목록 조회 | 200 | - |
| 2 | GET | `/books/{id}` | 도서 상세 조회 | 200 | 404 |
| 3 | POST | `/books` | 신규 도서 등록 | 201 | 400 |
| 4 | PATCH | `/books/{id}` | 도서 수정 / AI 표지 저장 (보낸 항목만) | 200 | 400, 404 |
| 5 | DELETE | `/books/{id}` | 도서 삭제 | 204 | 404 |

### 4-4. 상세

#### 1) GET /books — 도서 목록 조회

- 응답 `200 OK`

```json
[
  { "id": 1, "title": "어린 왕자", "content": "...", "coverImageUrl": null, "createdAt": "2026-12-04", "updatedAt": "2026-12-04" },
  { "id": 2, "title": "별을 세는 밤", "content": "...", "coverImageUrl": "data:image/png;base64,...", "createdAt": "2026-12-04", "updatedAt": "2026-12-04" }
]
```

#### 2) GET /books/{id} — 도서 상세 조회

- 경로 변수: `id` (Long)
- 응답 `200 OK`: Book 객체
- 응답 `404 Not Found`

```json
{ "message": "Book not found: id=99" }
```

#### 3) POST /books — 신규 도서 등록

- 요청 본문

```json
{ "title": "어린 왕자", "content": "사막에 불시착한 비행사가 ..." }
```

| 필드 | 필수 | 규칙 |
|---|---|---|
| title | O | 공백 금지, 최대 50자 |
| content | O | 공백 금지, 최대 1000자 |

- `createdAt`, `updatedAt`은 서버가 자동 기록 (요청에 포함되어도 무시)
- 응답 `201 Created`: 저장된 Book 객체 (`id` 포함)
- 응답 `400 Bad Request`

```json
{ "message": "제목은 필수입니다." }
```

#### 4) PATCH /books/{id} — 도서 수정 / AI 표지 저장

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
- 응답 `404 Not Found`: `{ "message": "Book not found: id=99" }`

#### 5) DELETE /books/{id} — 도서 삭제

- 응답 `204 No Content` (본문 없음)
- 응답 `404 Not Found`: `{ "message": "Book not found: id=99" }`

### 4-5. 오류 응답 형식

| 상태 코드 | 상황 | 응답 예시 |
|---|---|---|
| 400 Bad Request | 필수 값 누락, 공백, 길이 초과 | `{ "message": "제목은 필수입니다." }` |
| 404 Not Found | 없는 도서 id | `{ "message": "Book not found: id=99" }` |

### 4-6. 계층 간 약속 (BookService 메서드)

Controller와 Service를 나눠 작업하기 위해 메서드 이름과 형태를 먼저 정합니다.

```java
List<Book> findAll();
Book findById(Long id);          // 없으면 BookNotFoundException
Book create(Book book);
Book update(Long id, Book book); // null이 아닌 항목만 수정
void delete(Long id);            // 없으면 BookNotFoundException
```
