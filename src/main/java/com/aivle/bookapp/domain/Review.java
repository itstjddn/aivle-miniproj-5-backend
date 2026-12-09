package com.aivle.bookapp.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/*
 * 리뷰 엔티티 (reviews 테이블)
 * - 도서 1권에 리뷰 여러 개 (books 1 : N reviews)
 * - 회원 1명이 리뷰 여러 개 (users 1 : N reviews)
 * - 응답 JSON: id, content, createdAt, authorId, authorNickname
 *   (book, user 객체 전체는 @JsonIgnore로 응답에서 제외)
 */
@Entity
@Table(name="reviews")
@Getter
@Setter
@NoArgsConstructor   // JPA가 객체를 만들 때 기본 생성자가 필요함
@AllArgsConstructor
public class Review {

    // PK: DB가 자동으로 1, 2, 3... 번호를 붙임
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)       // 남의 책 리뷰 덮어쓰기 방지
    private Long id;

    // 리뷰 내용: 공백 금지, 200자 이하
    // @Column은 DB 제약, @NotBlank·@Size는 요청을 받을 때 @Valid로 검사 (실패하면 400)
    @Column(nullable = false, length=200)
    @NotBlank(message = "리뷰 내용을 입력해 주세요.")
    @Size(max=200, message = "200자 이하로 입력해주세요.")
    private String content;

    // 작성자: 누가 썼는지 (FK user_id → users.id)
    // 작성자는 요청 본문이 아니라 세션의 로그인 사용자로 서버가 넣음 → 본인 리뷰만 삭제(403) 확인에 사용
    @ManyToOne(fetch = FetchType.LAZY)   // LAZY: 리뷰를 불러올 때 회원 정보는 실제로 쓸 때만 가져옴
    @JoinColumn(name="user_id", nullable=false)
    @JsonIgnore   // 응답 JSON에서 제외 (비밀번호 등 회원 정보 노출 방지). DB에는 그대로 저장됨
    private User user;

    // 도서: 어느 책의 리뷰인지 (FK book_id → books.id)
    // 리뷰가 있는 책을 지울 때는 FK 때문에 리뷰를 먼저 지워야 함 (BookService.delete)
    @ManyToOne(fetch = FetchType.LAZY)   // LAZY: 리뷰를 불러올 때 도서 정보는 실제로 쓸 때만 가져옴
    @JoinColumn(name="book_id", nullable=false)   // referencedColumnName을 안 주면 상대 엔티티의 PK(id)를 참조
    @JsonIgnore   // 응답 JSON에서 제외 (리뷰마다 책 전체·표지 base64가 딸려 나가지 않도록). DB에는 그대로 저장됨
    private Book book;

    // 작성일: 서버가 자동 기록, 한 번 저장하면 수정 불가 (리뷰는 수정 기능 없음 → updatedAt 없음)
    @Column(nullable = false, updatable = false)
    private LocalDate createdAt;

    // DB에 처음 저장되기 직전에 JPA가 자동 실행
    @PrePersist
    void onCreate() {
        this.createdAt = LocalDate.now();
    }

    // 응답 JSON에 작성자 id만 내보냄 → 프론트에서 로그인 사용자 id와 비교해 삭제 버튼 표시
    // (@Getter는 필드 getter만 만들어서 직접 작성)
    public Long getAuthorId() {
        return user != null ? user.getId() : null;
    }

    // 응답 JSON에 작성자 닉네임만 내보냄 → 리뷰 목록에 "작성자" 표시
    public String getAuthorNickname(){
        return user != null ? user.getNickname() : null;
    }
}
