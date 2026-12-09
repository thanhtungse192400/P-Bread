package com.pbread.exception;

import com.pbread.common.constant.ErrorCode;

public class UnauthorizedException extends AppException {

    public UnauthorizedException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public UnauthorizedException(String message) {
        super(ErrorCode.UNAUTHORIZED, message);
    }
}
