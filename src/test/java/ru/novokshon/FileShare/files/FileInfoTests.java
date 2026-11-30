package ru.novokshon.FileShare.files;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Проверяет десятичные пороги единиц и округление размера для таблиц файлов. */
class FileInfoTests {
    @ParameterizedTest
    @CsvSource({
            "0, '0 байт'",
            "999, '999 байт'",
            "1000, '1 КБ'",
            "1234, '1,23 КБ'",
            "999999, '999 КБ'",
            "1000000, '1 МБ'",
            "999000000, '999 МБ'",
            "1000000000, '1 ГБ'"
    })
    void displaysSizeUsingDecimalUnits(long bytes, String expected) {
        var file = new FileService.FileInfo(UUID.randomUUID(), "report.pdf", bytes, Instant.EPOCH, "ivan");

        assertThat(file.formattedSize()).isEqualTo(expected);
    }
}
