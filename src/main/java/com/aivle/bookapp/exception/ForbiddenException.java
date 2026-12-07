package com.aivle.bookapp.exception;

/*
 * 로그인은 했지만 남의 책을 수정·삭제하려 할 때 던지는 예외 (403 Forbidden 대상)
 * - 403 = "누구인지는 알지만 권한이 없음" (401과 구분)
 * - BookService의 update, delete에서 작성자 id와 로그인 사용자 id가 다르면 발생
 * - GlobalExceptionHandler에서 403 + { "message": "본인이 작성한 도서만 수정·삭제할 수 있습니다." } 로 변환
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException() {
        super("본인이 작성한 도서만 수정·삭제할 수 있습니다.");
    }
}
