package com.aivle.bookapp.repository;

import com.aivle.bookapp.domain.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/*
 * 리뷰 DB 접근 (reviews 테이블)
 * - JpaRepository<Review, Long>: save, findById, findAll, deleteById 등 기본 메서드는 자동 제공
 * - 아래 메서드는 몸통 없이 "이름"만 적으면 스프링이 이름을 읽고 쿼리를 자동으로 만들어 줌
 * - Book_Id의 밑줄(_): Review 안의 book 필드의 id → book_id 컬럼
 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // 특정 도서의 리뷰 목록, 최신순 (GET /books/{bookId}/reviews)
    // findBy + Book_Id(조건: book_id = ?) + OrderByIdDesc(정렬: 리뷰 id 내림차순 = 최근에 쓴 것부터)
    // → select * from reviews where book_id = ? order by id desc
    List<Review> findByBook_IdOrderByIdDesc(Long bookId);

    // 특정 도서의 리뷰 전부 삭제 (BookService.delete에서 책을 지우기 전에 호출)
    // 리뷰가 book_id FK로 책을 가리키고 있어서, 리뷰를 먼저 지워야 책 삭제 시 FK 오류(500)가 안 남
    // deleteBy로 시작하는 메서드는 @Transactional 안에서 호출해야 함
    // → delete from reviews where book_id = ?
    void deleteByBook_Id(Long bookId);

    // 특정 회원이 쓴 리뷰 전부 삭제 (회원 탈퇴 시)
    void deleteByUser_Id(Long userId);

    // 특정 회원의 책에 달린 리뷰 전부 삭제 (다른 사람이 쓴 리뷰 포함, 회원 탈퇴시)
    void deleteByBook_User_Id(Long bookUserId);
}
