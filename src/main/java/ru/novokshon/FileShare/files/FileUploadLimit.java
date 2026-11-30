package ru.novokshon.FileShare.files;

import org.springframework.util.unit.DataSize;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Настроенный лимит одного файла, общий для проверки загрузки и интерфейса.
 * @param bytes максимальный размер файла в байтах или отрицательное значение для отключения лимита
 */
record FileUploadLimit(long bytes) {
    /** Размер одного кибибайта в байтах. */
    private static final long KILOBYTE = DataSize.ofKilobytes(1).toBytes();

    /** Размер одного мебибайта в байтах. */
    private static final long MEGABYTE = DataSize.ofMegabytes(1).toBytes();

    boolean allows(long size) {
        return bytes < 0 || size <= bytes;
    }

    String description() {
        if (bytes < 0) {
            return "Размер файла не ограничен.";
        }
        String amount;
        if (bytes >= MEGABYTE && bytes % MEGABYTE == 0) {
            amount = bytes / MEGABYTE + " МБ";
        } else if (bytes >= KILOBYTE && bytes % KILOBYTE == 0) {
            amount = bytes / KILOBYTE + " КБ";
        } else {
            amount = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU")).format(bytes) + " байт";
        }
        return "Максимальный размер файла — " + amount + ".";
    }
}
