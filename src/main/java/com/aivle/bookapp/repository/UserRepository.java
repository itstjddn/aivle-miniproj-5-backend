package com.aivle.bookapp.repository;

import com.aivle.bookapp.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    /* 로그인: id로 DB에서 회원 정보 찾아오기(1단계) -> 비번 비교해서 맞으면 로그인 성공(2단계)
       1단계를 위한 메서드 */
    Optional<User> findByUsername(String username);

    // 회원가입: 아이디 중복 확인
    boolean existsByUsername(String username);
}
