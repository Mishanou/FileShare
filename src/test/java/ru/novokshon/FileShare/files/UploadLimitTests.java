package ru.novokshon.FileShare.files;

import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.unit.DataSize;

import static org.assertj.core.api.Assertions.assertThat;

/** Проверяет общий лимит загрузки в настройках сервлетов и обработке ошибок. */
class UploadLimitTests {
    @Test
    void usesTheConfiguredLimitAndLeavesRoomForTheMultipartForm() {
        MultipartProperties properties = new MultipartProperties();
        DataSize size = DataSize.ofMegabytes(12);
        properties.setMaxFileSize(size);
        FileUploadConfiguration configuration = new FileUploadConfiguration();

        FileUploadLimit limit = configuration.fileUploadLimit(properties);
        MultipartConfigElement servlet = configuration.multipartConfigElement(properties, limit);

        assertThat(servlet.getMaxFileSize()).isEqualTo(size.toBytes());
        assertThat(servlet.getMaxRequestSize()).isGreaterThan(servlet.getMaxFileSize());
        assertThat(limit.description()).contains("12 МБ");
    }

    @Test
    void suppliesTheConfiguredLimitOnlyForTheContainerUploadError() {
        FileExceptionHandler handler = new FileExceptionHandler(new FileUploadLimit(512 * 1024));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, HttpStatus.CONTENT_TOO_LARGE.value());
        ExtendedModelMap uploadError = new ExtendedModelMap();

        handler.addUploadLimitForContainerError(request, uploadError);

        assertThat(uploadError.asMap()).containsEntry("uploadLimit", "Максимальный размер файла — 512 КБ.");

        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, HttpStatus.NOT_FOUND.value());
        ExtendedModelMap notFound = new ExtendedModelMap();
        handler.addUploadLimitForContainerError(request, notFound);
        assertThat(notFound.asMap()).doesNotContainKey("uploadLimit");
    }
}
