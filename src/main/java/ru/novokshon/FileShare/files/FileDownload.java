package ru.novokshon.FileShare.files;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * Заголовки и содержимое ответа на скачивание файла.
 * @param originalName имя файла, передаваемое браузеру
 * @param sizeBytes размер сохранённого содержимого в байтах
 * @param content необязательное тело ответа для чтения один раз, отсутствует при HEAD-запросе
 */
public record FileDownload(String originalName, long sizeBytes, Resource content) {
    /** {@return ответ скачивания с исходным именем файла и отключённым кешированием} */
    public ResponseEntity<Resource> response() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(originalName, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(sizeBytes)
                .body(content);
    }
}
