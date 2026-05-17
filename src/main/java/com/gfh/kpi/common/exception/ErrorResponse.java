package com.gfh.kpi.common.exception;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

/** Standard API error body: {@code { code, message_ru, message_kg, details }}. */
public record ErrorResponse(
        String code,
        @JsonProperty("message_ru") String messageRu,
        @JsonProperty("message_kg") String messageKg,
        Map<String, Object> details) {

    public static ErrorResponse of(ErrorCode code, Map<String, Object> details) {
        return new ErrorResponse(code.name(), code.messageRu(), code.messageKg(), details);
    }
}
