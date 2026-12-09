package com.pbread.exception;

import com.pbread.common.constant.ErrorCode;

public class BusinessValidationException extends AppException {

    public BusinessValidationException(String message) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }
}
