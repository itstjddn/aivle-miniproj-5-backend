package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.domain.Rating;
import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.BookNotFoundException;
import com.aivle.bookapp.exception.InvalidRatingException;
import com.aivle.bookapp.exception.LoginFailedException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.repository.BookRepository;
import com.aivle.bookapp.repository.RatingRepository;
import com.aivle.bookapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RatingService {
    private final RatingRepository ratingRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;

    // 별점이 0.5 ~ 5 사이이고 0.5 단위인지 검사
    private void validateScore(Double score) {
        if (score==null || score < 0.5 || score > 5.0 || (score*2)%1 != 0) {
            throw new InvalidRatingException();
        }
    }

    // 별점 등록/수정
    @Transactional
    public Book rate(Long userId, Long bookId, Double score) {
        validateScore(score);

        User user = userRepository.findById(userId)
                .orElseThrow(UnauthorizedException::new);
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        // 별점 처음 등록 or 수정
        Rating rating = ratingRepository.findByUser_IdAndBook_Id(userId, bookId)  // 이미 남긴 별점 가져오기
                .orElseGet(() -> {    // 없으면 처음 등록
                    Rating newRating = new Rating();
                    newRating.setUser(user);
                    newRating.setBook(book);
                    return newRating;
                });
        rating.setScore(score);
        ratingRepository.save(rating);

        updateBookRating(book);
        return book;
    }

    // 내가 남긴 별점 취소하기
    @Transactional
    public Book cancel(Long userId, Long bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        ratingRepository.findByUser_IdAndBook_Id(userId, bookId)
                .ifPresent(ratingRepository::delete);     // (해당 rating) -> ratingRepository.delete(해당 rating)

        updateBookRating(book);
        return book;
    }

    // 내가 남긴 별점 조회 (별점 준 적 없으면 null)
    @Transactional(readOnly = true)
    public Double findMyRating(Long userId, Long bookId) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }
        return ratingRepository.findByUser_IdAndBook_Id(userId, bookId)
                .map(Rating::getScore)
                .orElse(null);
    }

    // 책의 평균 별점, 별점 준 인원수를 지금 rating DB 기준으로 갱신하여 Book에 저장
    private void updateBookRating(Book book) {
        Double average = ratingRepository.findAverageByBook_Id(book.getId());
        long count = ratingRepository.countByBook_Id(book.getId());

        double rounded = average==null ? 0.0 : Math.round(average*10)/10.0;  // 별점이 하나도 안 남았을 땐 0.0으로
        book.setRatingAverage(rounded);
        book.setRatingCount((int)count);
        // bookRepository.save(book); 생략 가능. @Transactional 안에서 엔티티 값을 바꾸면 끝날 때 자동으로 update됨
    }
}
