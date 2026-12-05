package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.DomainException;

public class NotSupportToolException extends DomainException {

    public NotSupportToolException() {
        super("NOT_SUPOORT_TOOL", "미지원 툴입니다.");
    }
}
