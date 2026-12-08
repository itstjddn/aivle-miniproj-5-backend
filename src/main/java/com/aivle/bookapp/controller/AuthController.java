package com.aivle.bookapp.controller;

import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")   // API 주소 공통 부분
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    // 회원 가입
    @PostMapping("/signup")
    public ResponseEntity<User> signup(@Valid @RequestBody User request) {
        User user = userService.signup(request.getUsername(), request.getPassword(), request.getNickname());
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    // 로그인
    @PostMapping("/login")
    public User login(@RequestBody User request, HttpServletRequest httpRequest) {   // HttpServletReqeust: 들어온 HTTP 요청 전체를 통째로 담은 객체
        User user = userService.login(request.getUsername(), request.getPassword());

        // 기존 세션이 있으면 버림
        HttpSession oldSession = httpRequest.getSession(false);   // 세션 있으면 꺼내고, 없으면 null (새로 안 만듦)
        if (oldSession != null) {
            oldSession.invalidate();   // 세션 번호(JSESSIONID) 폐기되고 세션 안의 값 전부 지워짐
        }

        // 세션 새로 만들고 로그인한 회원 id 적어둠. 브라우저에 세션 번호 쿠키 발급
        HttpSession session = httpRequest.getSession();   // 세션 있으면 꺼내고 없으면 새로 만듦 -> 없으니까 새로 만들어짐
        session.setAttribute("userId", user.getId());

        return user;
    }

    // 로그아웃(세션 없앰) -> 204
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session!=null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    // 내 정보 - 새로고침 후에도 로그인 상태 유지되도록. 프론트에서 App 시작할 때 호출
    @GetMapping("/me")
    public User me(@SessionAttribute(name = "userId", required=false) Long loginUserId) {
        if (loginUserId==null) {
            throw new UnauthorizedException();
        }
        return userService.findById(loginUserId);
    }

    // 회원 정보 수정
    @PatchMapping("/me")
    public User updateMe(
            @SessionAttribute(name = "userId", required = false) Long loginUserId,
            @RequestBody User request
    ) {
        if (loginUserId == null) {
            throw new UnauthorizedException();
        }
        return userService.updateUser(loginUserId, request.getNickname(), request.getPassword());
    }

    // 회원 탈퇴
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(
            @SessionAttribute(name = "userId", required = false) Long loginUserId,
            @RequestBody User request,
            HttpServletRequest httpRequest
    ) {
        if (loginUserId == null) {
            throw new UnauthorizedException();
        }

        userService.deleteUser(loginUserId, request.getPassword());

        // 탈퇴 완료 후 세션 무효화 (로그아웃 처리)
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.noContent().build();
    }
}