package com.aivle.bookapp.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name="books")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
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

    @Column(nullable = false, updatable = false)
    private LocalDate createdAt;

    private LocalDate updatedAt;

    /* 서버가 시간 자동 기록 (request에 시간 포함되어도 무시)
    * JPA가 아래 메서드를 자동 실행함 */
    @PrePersist   // 엔티티가 DB에 처음 저장되기 직전에 자동으로 실행할 메서드를 지정하는 어노테이션
    void onCreate() {
        this.createdAt = LocalDate.now();
        this.updatedAt = LocalDate.now();
    }

    @PreUpdate   //  엔티티의 변경 사항이 DB에 업데이트되기 직전에 자동으로 실행할 메서드를 지정하는 어노테이션
    void onUpdate() {
        this.updatedAt = LocalDate.now();
    }
}
