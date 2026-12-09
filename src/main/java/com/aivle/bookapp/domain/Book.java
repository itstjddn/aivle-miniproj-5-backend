package com.aivle.bookapp.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="books")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @Column(nullable = false, length=50)
    @NotBlank(message = "제목은 필수입니다.")
    @Size(max=50, message = "50자 이하로 입력해주세요.")
    private String title;

    @Column(nullable = false, length=1000)
    @NotBlank(message = "내용은 필수입니다.")
    @Size(max = 1000, message = "1000자 이하로 입력해주세요.")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String coverImageUrl;

    /*
    * (users 1 : N books) -> book 입장에서 ManyToOne.
    * ManyToOne : 두 DB를 연결하겠다. 상대 테이블의 PK (또는 지정한 필드)를 내 테이블에 FK로 적어두기.
    * DB에는 user_id(FK) 칼럼으로 저장
    * @JsonIgnore : 응답에 User 전체가 나가지 않도록(비번 나가면 안됨) & 요청에 작성자를 넣어 보내도 무시하도록.
    */
    @ManyToOne(fetch = FetchType.LAZY)    // LAZY : User는 Book을 불러올 때마다 바로가 아니라 실제로 쓸 때만 가져온다
    @JoinColumn(name="user_id", nullable=false)  // referencedColumnName=~ 옵션 주지 않으면 해당 객체의 PK를 가져옴.
    @JsonIgnore   // JSON 변환(요청, 응답)에서 제외.
    private User user;

    // 별점이 매겨지거나 취소될 때마다 rating 다시 계산됨
    // 별점 평균
    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Double ratingAverage = 0.0;

    // 별점 준 사람 수
    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Integer ratingCount = 0;

    @Column(nullable = false, updatable = false)
    @JsonFormat(pattern = "yyyy-MM-dd")    // DB 저장은 시간까지, 응답은 날짜만
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDateTime updatedAt;

    /* 서버가 시간과 첫 별점 지표 자동 기록 (request에 값 포함되어도 무시)
    * JPA가 아래 메서드를 자동 실행함 */
    @PrePersist   // 엔티티가 DB에 처음 저장되기 직전에 자동으로 실행할 메서드를 지정하는 어노테이션
    void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();

        if (this.ratingAverage == null) this.ratingAverage = 0.0;
        if (this.ratingCount == null) this.ratingCount = 0;
    }

    @PreUpdate   //  엔티티의 변경 사항이 DB에 업데이트되기 직전에 자동으로 실행할 메서드를 지정하는 어노테이션
    void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /*
     * Book을 응답으로 내보낼 때 AuthorId(책 작성자와 동일한지 확인 목적), AuthorNickName(작성자 이름 화면에 표시 목적) 필요하고,
     @Getter는 Book에 있는 필드의 getter만 자동 생성하므로 따로 getter를 만들어줘야 함.
     */
    public Long getAuthorId() {
        return user!=null ? user.getId() : null;
    }

    public String getAuthorNickname() {
        return user!=null ? user.getNickname() : null;
    }
}
