package com.pbread.exception;

import com.pbread.common.constant.ErrorCode;

public class ForbiddenOperationException extends AppException {

    public ForbiddenOperationException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public ForbiddenOperationException(String message) {
        super(ErrorCode.FORBIDDEN, message);
    }
}
