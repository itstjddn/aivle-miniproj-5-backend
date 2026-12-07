package com.aivle.bookapp.exception;

/*
 * 로그인하지 않은 사용자가 등록·수정·삭제를 요청할 때 던지는 예외 (401 Unauthorized 대상)
 * - 401 = "누구인지 모름" → 프론트는 로그인 화면으로 이동
 * - 세션에 userId가 없거나, 세션의 userId에 해당하는 회원이 DB에 없을 때 발생
 * - GlobalExceptionHandler에서 401 + { "message": "로그인이 필요합니다." } 로 변환
 * - 메시지가 항상 같아서 생성자에 매개변수를 받지 않음
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException() {
        super("로그인이 필요합니다.");
    }
}
