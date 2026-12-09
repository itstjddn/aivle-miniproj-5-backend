package com.aivle.bookapp.repository;

import com.aivle.bookapp.domain.Rating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;

public interface RatingRepository extends JpaRepository<Rating, Long> {
    // Rating 테이블의 user_id, book_id(FK)로 별점 찾기
    Optional<Rating> findByUser_IdAndBook_Id(Long userId, Long bookId);

    // 이 책의 별점 평균 (별점이 하나도 없으면 null)
    // 평균 구하는 메서드 없어서 JPQL(엔티티 기준 SQL)로 직접 작성
    @Query("select avg(r.score) from Rating r where r.book.id = :bookId")    // DB 말고 Java 클래스 Rating을 보고 query문을 씀
    Double findAverageByBook_Id(@Param("bookId") Long bookId);     // @Param이 위의 query문의 :변수 와 연결됨

    // 이 책에 별점 남긴 사람 수
    long countByBook_Id(Long bookId);

    // 이 책의 별점 전부 삭제 (책 삭제 전 호출)
    void deleteByBook_Id(Long bookId);

    /* 회원 탈퇴 처리용 */
    // 이 회원이 남겼던 Rating 전부 찾기 (어느 책에 별점 줬는지 필요)
    List<Rating> findByUser_Id(Long userId);

    // 이 회원이 남긴 별점 전부 삭제
    void deleteByUser_Id(Long userId);

    // 이 회원의 책에 달린 별점 전부 삭제
    void deleteByBook_User_Id(Long bookUserId);
}
