package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.BookNotFoundException;
import com.aivle.bookapp.exception.ForbiddenException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.repository.BookRepository;
import com.aivle.bookapp.repository.RatingRepository;
import com.aivle.bookapp.repository.ReviewRepository;
import com.aivle.bookapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository bookRepository;
    // 로그인 기능 추가: 도서 등록 시 작성자(User)를 DB에서 찾기 위해 사용
    private final UserRepository userRepository;
    // 책 리뷰 기능 추가
    private final ReviewRepository reviewRepository;
    // 책 삭제 전 별점 먼저 지우기 위해 사용
    private final RatingRepository ratingRepository;

    // 조회 (read/all)
    @Transactional(readOnly = true)
    public List<Book> findAll(String sort) {
        Sort order = switch (sort) {
            case "oldest" -> Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));     // 시간 동일하면 id 기준으로
            case "title" -> Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id"));
            case "rating" -> Sort.by(Sort.Order.desc("ratingAverage"), Sort.Order.desc("ratingCount"), Sort.Order.desc("id"));   // 별점 평균 높은 순 -> 별점 준 인원 많은 순 -> id 순
            default -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));    // 최신순
        };
        return bookRepository.findAll(order);
    }

    // 조회 (read/id)
    @Transactional(readOnly = true)
    public Book findById(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new BookNotFoundException(id));
    }

    /*
     생성 (create)
     userId: Controller가 세션에서 꺼낸 로그인 사용자 id (요청 본문의 값은 믿지 않음)
     Book의 user_id가 NOT NULL이라 작성자를 반드시 넣어야 저장됨
     findById는 Optional<User>를 반환 → orElseThrow로 User를 꺼냄
     (세션에 id는 있는데 회원이 없으면, 예: 서버 재시작으로 H2 초기화 → 다시 로그인 필요 401)
     */
    @Transactional
    public Book create(Book book, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException());
        book.setUser(user); // 작성자는 세션 기준으로 서버가 지정
        return bookRepository.save(book);
    }

    /*
     수정 (update) - 도서 수정 + AI 표지 저장 (PATCH 부분 수정)
     작성자 본인만 수정 가능 → 수정하기 "전에" 본인 확인
     Long은 객체라서 == 대신 equals로 값 비교 (==는 주소 비교라 큰 숫자에서 틀릴 수 있음)
     */
    @Transactional
    public Book update(Long id, Book book, Long userId) {
        Book saved = findById(id); // 없는 책이면 여기서 BookNotFoundException (404)

        // userId 가 다를때 → 남의 책이므로 403
        if(!userId.equals(saved.getUser().getId())) {
            throw new ForbiddenException();
        }

        if(book.getTitle() != null) {
            if(book.getTitle().isBlank() || book.getTitle().length() > 50) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "제목은 1-50자로 입력해주세요.");
            }
            saved.setTitle(book.getTitle());
        }

        if(book.getContent() != null) {
            if(book.getContent().isBlank() || book.getContent().length() > 1000) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "내용은 1-1000자로 입력해주세요.");
            }
            saved.setContent(book.getContent());
        }

        if(book.getCoverImageUrl() != null) {
            saved.setCoverImageUrl(book.getCoverImageUrl());
        }

        return bookRepository.save(saved);
    }

    /*
      삭제 (delete)
      작성자를 확인하려면 책을 꺼내야 하므로 existsById 대신 findById 사용
      작성자 본인만 삭제 가능 (update와 같은 방식으로 확인)
     */
    @Transactional
    public void delete(Long id, Long userId) {
        Book saved = findById(id); // 없는 책이면 여기서 BookNotFoundException (404)

        // id가 없을때 (위 findById에서 이미 처리되므로 실제로는 여기까지 오지 않음)
        if(!bookRepository.existsById(id)){
            throw new BookNotFoundException(id);
        }

        // userId 가 다를때 → 남의 책이므로 403
        if(!userId.equals(saved.getUser().getId())) {
            throw new ForbiddenException();
        }

        // review, rating이 book_id FK로 책을 가리키므로 먼저 삭제
        reviewRepository.deleteByBook_Id(id);
        ratingRepository.deleteByBook_Id(id);

        // 책 삭제
        bookRepository.deleteById(id);
    }

}
