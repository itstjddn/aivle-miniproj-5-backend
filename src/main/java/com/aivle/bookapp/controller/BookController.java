package com.aivle.bookapp.controller;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.exception.ForbiddenException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.service.BookService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequiredArgsConstructor
@RestController
public class BookController {
    private final BookService bookService;

    /*
     * 세션에서 로그인한 사용자 id 꺼내기 (등록·수정·삭제 공통)
     * - HttpSession: 매개변수에 적으면 Spring이 현재 요청의 세션(JSESSIONID 쿠키 기준)을 넣어 줌
     * - "userId": 로그인 시 session.setAttribute("userId", ...)로 넣는 키와 같아야 함
     * - getAttribute는 Object를 반환 → (Long)으로 형변환
     * - 값이 없으면 로그인하지 않은 것 → UnauthorizedException (401)
     * - 작성자를 요청 파라미터/본문이 아닌 세션에서 정하므로 다른 사람인 척할 수 없음
     */
    private Long getLoginUserId(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");

        if(userId == null)
            throw new UnauthorizedException();
        return userId;
    }

    // 조회(GET 2종)는 로그인 없이 누구나 가능 → 세션 확인 안 함
    @GetMapping("/books")
    public List<Book> findAll(String sort) {
        Sort order = switch (sort) {
            case "oldest" -> Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));     // 시간 동일하면 id 기준으로
            case "title" -> Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id"));
            default -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));    // 최신순
        };
        return bookService.findAll(order);
    }

    @GetMapping("/books/{id}")
    public Book findById(@PathVariable Long id) {
        return bookService.findById(id);
    }

    // 등록: 로그인 사용자만 (작성자 = 세션의 로그인 사용자)
    @PostMapping("/books")
    public ResponseEntity<Book> create(@Valid @RequestBody Book book, HttpSession session) {
        Long userId = getLoginUserId(session); // 로그인 안 했으면 401
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(bookService.create(book, userId));
    }

    // 수정 / AI 표지 저장: 작성자 본인만 (본인 확인은 Service에서 → 아니면 403)
    @PatchMapping("/books/{id}")
    public Book update(@PathVariable Long id,@RequestBody Book book, HttpSession session) {
        Long userId = getLoginUserId(session); // 로그인 안 했으면 401
        return bookService.update(id, book,  userId);
    }

    // 삭제: 작성자 본인만 (본인 확인은 Service에서 → 아니면 403)
    @DeleteMapping("/books/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, HttpSession session) {
        Long userId = getLoginUserId(session); // 로그인 안 했으면 401
        bookService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }
}
