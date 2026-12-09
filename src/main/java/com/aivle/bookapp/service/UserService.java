package com.aivle.bookapp.service;

import com.aivle.bookapp.domain.Book;
import com.aivle.bookapp.domain.Rating;
import com.aivle.bookapp.domain.User;
import com.aivle.bookapp.exception.DuplicateUsernameException;
import com.aivle.bookapp.exception.LoginFailedException;
import com.aivle.bookapp.exception.UnauthorizedException;
import com.aivle.bookapp.repository.BookRepository;
import com.aivle.bookapp.repository.RatingRepository;
import com.aivle.bookapp.repository.ReviewRepository;
import com.aivle.bookapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final BookRepository bookRepository;
    private final ReviewRepository reviewRepository;
    private final RatingRepository ratingRepository;
    private final RatingService ratingService;

    // 회원가입
    // 회원가입
    @Transactional
    public User signup(String username, String password, String nickname) {
        // 비번 해싱 전 길이 검사 -> 안 맞으면 400
        if ((password == null) || password.length() < 8 || password.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 8-20자로 입력해주세요.");
        }

        // 닉네임 유효성 검사 -> 안 맞으면 400
        if (nickname == null || nickname.isBlank() || nickname.trim().length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "닉네임은 1-20자로 입력해주세요.");
        }
        String trimmedNickname = nickname.trim();

        // 아이디 중복 확인 -> 409
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUsernameException(username);
        }

        // 닉네임 중복 확인 -> 409
        if (userRepository.existsByNickname(trimmedNickname)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다.");
        }

        // 비밀번호 해싱하고 저장
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(trimmedNickname);
        return userRepository.save(user);
    }

    // 로그인
    @Transactional(readOnly = true)
    public User login(String username, String password) {
        // 아이디로 회원 찾기
        User user = userRepository.findByUsername(username)
                .orElseThrow(LoginFailedException::new);    // 없는 아이디

        // 비밀번호 비교
        if (!passwordEncoder.matches(password, user.getPassword())) {    // 입력된 비밀번호를 같은 방식으로 해싱해서 해싱처리되어 DB에 저장된 비번과 비교
            throw new LoginFailedException();           // 비밀번호 불일치
        }

        return user;
    }

    // 회원 조회
    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(UnauthorizedException::new);
    }

    // 회원 정보 수정
    @Transactional
    public User updateUser(Long id, String nickname, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(UnauthorizedException::new);

        // 닉네임 검사 -> 안 맞으면 400
        if (nickname == null || nickname.isBlank() || nickname.trim().length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "닉네임은 1-20자로 입력해주세요.");
        }
        String trimmedNickname = nickname.trim();

        // 다른 회원이 사용 중인 닉네임인지 확인 -> 409
        if (userRepository.existsByNicknameAndIdNot(trimmedNickname, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다.");
        }

        // 새 비밀번호를 입력한 경우에만 길이 검사(8-20자) 후 해싱
        String encodedPassword = null;
        if (newPassword != null && !newPassword.isBlank()) {
            if (newPassword.length() < 8 || newPassword.length() > 20) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호는 8-20자로 입력해주세요.");
            }
            encodedPassword = passwordEncoder.encode(newPassword);
        }

        user.updateProfile(trimmedNickname, encodedPassword);
        return user;
    }

    // 회원 탈퇴
    @Transactional
    public void deleteUser(Long id, String password) {
        User user = userRepository.findById(id)
                .orElseThrow(UnauthorizedException::new);

        // 비밀번호 미입력 또는 불일치 검사
        if (password == null || password.isBlank() || !passwordEncoder.matches(password, user.getPassword())) {
            throw new LoginFailedException();
        }

        // 이 회원이 별점을 남긴 다른 사람들 책 찾기
        List<Book> ratedBooks = ratingRepository.findByUser_Id(id).stream()
                .map(Rating::getBook)
                .filter(book -> !book.getUser().getId().equals(id))    // 내가 쓴 책은 삭제되므로 제외
                .toList();

        // 별점 & 리뷰 삭제                               // delete 순서
        ratingRepository.deleteByUser_Id(id);           // 1-1. 이 회원이 남긴 별점
        ratingRepository.deleteByBook_User_Id(id);      // 1-2. 이 회원의 책에 달린 다른 사람 별점
        reviewRepository.deleteByUser_Id(id);           // 2-1. 이 회원이 쓴 리뷰
        reviewRepository.deleteByBook_User_Id(id);      // 2-2. 이 회원이 책에 달린 다른 사람 리뷰
        bookRepository.deleteByUser_Id(id);             // 3. 이 회원의 책
        userRepository.delete(user);                    // 4. 회원

        // 별점이 삭제된 다른 사람 책들의 별점 지표 재계산
        ratedBooks.forEach(ratingService::updateBookRating);
    }
}