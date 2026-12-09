package com.pbread.exception;

import com.pbread.common.constant.ErrorCode;

public class DuplicateResourceException extends AppException {

    public DuplicateResourceException(String message) {
        super(ErrorCode.DUPLICATE_RESOURCE, message);
    }
}
