package com.gfh.kpi.common.exception;

import org.springframework.http.HttpStatus;

/** Application error catalogue. Each code carries its HTTP status and bilingual messages. */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Ошибка валидации", "Текшерүү катасы"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Требуется аутентификация", "Аутентификация талап кылынат"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Доступ запрещён", "Кирүүгө тыюу салынган"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Неверный email или пароль", "Туура эмес email же сырсөз"),
    ACCOUNT_LOCKED(HttpStatus.UNAUTHORIZED, "Учётная запись временно заблокирована", "Аккаунт убактылуу бөгөттөлдү"),
    ACCOUNT_INACTIVE(HttpStatus.UNAUTHORIZED, "Учётная запись деактивирована", "Аккаунт деактивацияланган"),
    PASSWORD_EXPIRED(HttpStatus.FORBIDDEN, "Срок действия пароля истёк", "Сырсөздүн мөөнөтү бүттү"),
    WEAK_PASSWORD(HttpStatus.BAD_REQUEST, "Пароль не соответствует требованиям", "Сырсөз талаптарга жооп бербейт"),
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "Недействительный или просроченный токен", "Жараксыз же мөөнөтү бүткөн токен"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Недействительный refresh-токен", "Жараксыз refresh-токен"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Слишком много попыток, повторите позже", "Аракеттер өтө көп, кийинчерээк аракет кылыңыз"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "Пользователь не найден", "Колдонуучу табылган жок"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email уже используется", "Email мурунтан колдонулууда"),
    ORG_UNIT_NOT_FOUND(HttpStatus.NOT_FOUND, "Подразделение не найдено", "Бөлүм табылган жок"),
    ORG_UNIT_NOT_EMPTY(HttpStatus.CONFLICT, "Подразделение содержит сотрудников или дочерние узлы", "Бөлүмдө кызматкерлер же балдар бар"),
    CYCLE_DETECTED(HttpStatus.CONFLICT, "Обнаружена циклическая структура", "Циклдик түзүлүш аныкталды"),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "Запись была изменена другим пользователем", "Жазуу башка колдонуучу тарабынан өзгөртүлдү"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера", "Сервердин ички катасы");

    private final HttpStatus httpStatus;
    private final String messageRu;
    private final String messageKg;

    ErrorCode(HttpStatus httpStatus, String messageRu, String messageKg) {
        this.httpStatus = httpStatus;
        this.messageRu = messageRu;
        this.messageKg = messageKg;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }

    public String messageRu() {
        return messageRu;
    }

    public String messageKg() {
        return messageKg;
    }
}
