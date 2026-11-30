package ru.novokshon.FileShare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Запускает приложение Spring Boot. */
@SpringBootApplication
public class FileShareApplication {

	/**
	 * Запускает FileShare с переданными аргументами Spring Boot.
	 * @param args аргументы командной строки
	 */
	public static void main(String[] args) {
		SpringApplication.run(FileShareApplication.class, args);
	}

}
