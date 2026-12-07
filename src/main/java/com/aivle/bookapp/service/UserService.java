package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.DuplicateUsernameException;
import com.aivle.bookapp.exception.LoginFailedException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final String LOGIN_FAIL_MESSAGE = "아이디 또는 비밀번호가 올바르지 않습니다.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // 회원가입
    @Transactional
    public User signup(String username, String password, String nickname) {
        // 비번 해싱 전 길이 검사 -> 안 맞으면 400
        if ((password==null) || password.length() < 8 || password.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 8-20자로 입력해주세요.");
        }

        // 아이디 중복 확인 -> 409
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUsernameException(username);
        }

        // 비밀번호 해싱하고 저장
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname);
        return userRepository.save(user);
    }

    // 로그인
    @Transactional(readOnly = true)
    public User login(String username, String password) {
        // 아이디로 회원 찾기
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException());    // 없는 아이디

        // 비밀번호 비교
        if (!passwordEncoder.matches(password, user.getPassword())) {    // 입력된 비밀번호를 같은 방식으로 해싱해서 해싱처리되어 DB에 저장된 비번과 비교
            throw new LoginFailedException(LOGIN_FAIL_MESSAGE);           // 비밀번호 불일치
        }

        return user;
    }

    // 회원 조회
    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UnauthorizedException());
    }
}
