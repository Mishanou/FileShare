package ru.novokshon.FileShare.files;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

/** Настраивает обработку multipart-запросов по тому же лимиту, который приложение проверяет и отображает в интерфейсе. */
@Configuration(proxyBeanMethods = false)
class FileUploadConfiguration {
    /** Запас для границ частей multipart-запроса, заголовков и полей формы при загрузке одного файла. */
    private static final long REQUEST_OVERHEAD = DataSize.ofMegabytes(1).toBytes();

    @Bean
    FileUploadLimit fileUploadLimit(MultipartProperties properties) {
        return new FileUploadLimit(properties.getMaxFileSize().toBytes());
    }

    @Bean
    MultipartConfigElement multipartConfigElement(MultipartProperties properties, FileUploadLimit limit) {
        MultipartConfigElement defaults = properties.createMultipartConfig();
        long requestLimit = limit.bytes() < 0 ? -1 : Math.addExact(limit.bytes(), REQUEST_OVERHEAD);
        return new MultipartConfigElement(defaults.getLocation(), limit.bytes(), requestLimit,
                defaults.getFileSizeThreshold());
    }
}
