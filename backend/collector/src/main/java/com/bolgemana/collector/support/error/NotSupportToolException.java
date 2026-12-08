package com.bolgemana.collector.support.error;

import com.bolgemana.collector.support.error.base.DomainException;

public class NotSupportToolException extends DomainException {

    public NotSupportToolException() {
        super("COLLECT_UNSUPPORTED_SOURCE", "도구에 맞는 수집기를 찾지 못했습니다.");
    }
}
