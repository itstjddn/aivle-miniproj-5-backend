package com.aivle.bookapp.exception;

public class InvalidRatingException extends RuntimeException {
    public InvalidRatingException() {
        super("별점은 0.5점부터 5점까지 0.5점 단위로 입력해주세요.");
    }
}
