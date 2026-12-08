package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.domain.Review;
import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.BookNotFoundException;
import com.aivle.bookapp.exception.ForbiddenException;
import com.aivle.bookapp.exception.ReviewNotFoundException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.repository.BookRepository;
import com.aivle.bookapp.repository.ReviewRepository;
import com.aivle.bookapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<Review> findByBookId(Long bookId) {
        if(!bookRepository.existsById(bookId)){
            throw new BookNotFoundException(bookId);
        }
        return reviewRepository.findByBook_IdOrderByIdDesc(bookId);
    }

    @Transactional
    public Review create(Long bookId, Review review, Long userId) {
        // 작성자 조회 (없으면 401)
        User user = userRepository.findById(userId)
                .orElseThrow(UnauthorizedException::new);

        // 책 조회 (없으면 404)
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        // 리뷰에 작성자와 책 연결 후 저장
        review.setUser(user);
        review.setBook(book);
        return reviewRepository.save(review);
    }

    @Transactional
    public void delete(Long reviewId, Long userId) {
        // 리뷰 조회
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ReviewNotFoundException(reviewId));

        // 작성자 본인만 삭제 가능
        if(!review.getUser().getId().equals(userId)){
            throw new ForbiddenException("본인이 작성한 리뷰만 삭제할 수 있습니다.");
        }
        reviewRepository.delete(review);
    }

}
