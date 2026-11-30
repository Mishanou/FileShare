package ru.novokshon.FileShare.sharing;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Предоставляет статус HTTP и объяснение для пользователя, если ссылка недоступна. */
final class LinkUnavailableException extends ResponseStatusException {
    LinkUnavailableException(HttpStatus status, String explanation) {
        super(status, explanation);
    }

    static LinkUnavailableException invalid() {
        return new LinkUnavailableException(HttpStatus.NOT_FOUND, "Ссылка недействительна. Проверьте адрес.");
    }
}
