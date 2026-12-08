package com.aivle.bookapp.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name="users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique=true, length=20) // 중복 아이디 방지
    @NotBlank(message = "아이디는 필수입니다.")
    @Size(min=4, max=20, message = "아이디는 4-20자로 입력해주세요.")
    private String username;

    /*
    JsonProperty(...) : Jackson 라이브러리에게 이 필드는 request(회원가입, 로그인)일 때만 통과시키고
    User 객체를 response로 돌려줄 때는 내보내지 말라고 하는 것.
     */
    /*
    DB에는 BCrypt 해시가 저장되므로 여기서 길이 검사 X. UserService에서 해싱 전에 검사.
     */
    @Column(nullable = false, length=100)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotBlank(message = "비밀번호는 필수입니다.")
    private String password;

    @Column(nullable = false, length=20)
    @NotBlank(message = "닉네임은 필수입니다.")
    @Size(max = 20, message = "닉네임은 20자 이하로 입력해주세요.")
    private String nickname;

    @Column(nullable = false, updatable = false)
    private LocalDate createdAt;

    public void updateProfile(String nickname, String encodedPassword) {
        if (nickname != null && !nickname.isBlank()) {
            this.nickname = nickname;
        }
        if (encodedPassword != null && !encodedPassword.isBlank()) {
            this.password = encodedPassword;
        }
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDate.now();
    }
}
