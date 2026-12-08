package com.aivle.bookapp.controller;

import com.aivle.bookapp.domain.Review;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.service.ReviewService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RequiredArgsConstructor
@RestController
public class ReviewController {
    private final ReviewService reviewService;

    private Long getLoginUserId(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");

        if(userId == null)
            throw new UnauthorizedException();
        return userId;
    }

    @GetMapping("/books/{bookId}/reviews")
    public List<Review> findByBookId(@PathVariable Long bookId) {
        return reviewService.findByBookId(bookId);
    }

    @PostMapping("/books/{bookId}/reviews")
    public ResponseEntity<Review> create(@PathVariable Long bookId,
                                         @Valid @RequestBody Review review,
                                         HttpSession session) {
        Long userId = getLoginUserId(session);   // 로그인 안 했으면 401
        return new ResponseEntity<>(reviewService.create(bookId, review, userId), HttpStatus.CREATED);
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, HttpSession session) {
        Long userId = getLoginUserId(session);   // 로그인 안 했으면 401
        reviewService.delete(id, userId);        // 작성자 아니면 403
        return ResponseEntity.noContent().build();
    }


}
