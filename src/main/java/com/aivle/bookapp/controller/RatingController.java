package com.aivle.bookapp.controller;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.domain.Rating;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.service.RatingService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RequiredArgsConstructor
@RestController
@RequestMapping("/books/{bookId}/rating")
public class RatingController {
    private final RatingService ratingService;

    private Long getLoginUserId(HttpSession session) {
        Long userId = (Long) session.getAttribute("userId");

        if(userId == null)
            throw new UnauthorizedException();
        return userId;
    }

    // Rating을 HashMap 형태로 응답 (rating에는 평균&카운트가 없고 book은 너무 무거움)
    private Map<String, Object> toResponse(Book book, Double myScore) {
        Map<String, Object> body = new HashMap<>();
        body.put("ratingAverage", book.getRatingAverage());
        body.put("ratingCount", book.getRatingCount());
        body.put("myScore", myScore);
        return body;
    }

    // 별점 처음 등록 / 수정
    @PutMapping     // 새로 추가, 수정 한번에 하므로 put
    public Map<String, Object> rate(@PathVariable Long bookId,
                                    @RequestBody Rating request,
                                    HttpSession session) {
        Long userId = getLoginUserId(session);
        Book book = ratingService.rate(userId, bookId, request.getScore());
        return toResponse(book, request.getScore());
    }

    // 내가 남긴 별점 보기
    @GetMapping("/me")
    public Map<String, Double> findMyScore(@PathVariable Long bookId, HttpSession session) {
        Long userId = getLoginUserId(session);
        Map<String, Double> body = new HashMap<>();
        body.put("myScore", ratingService.findMyRating(userId, bookId));
        return body;
    }

    // 내 별점 취소
    @DeleteMapping
    public Map<String, Object> cancel(@PathVariable Long bookId, HttpSession session) {
        Long userId = getLoginUserId(session);
        Book book = ratingService.cancel(userId, bookId);
        return toResponse(book, null);
    }
}
