package ru.novokshon.FileShare;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Проверяет запуск приложения с PostgreSQL и отображение страниц ошибок по HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FileShareApplicationTests {
	@LocalServerPort
	private int port;

	@Test
	void contextLoads() {
	}

	@Test
	void rendersTheForbiddenPageForARequestWithoutCsrfToken() throws IOException, InterruptedException {
		HttpResponse<String> response = send(request("/login").POST(HttpRequest.BodyPublishers.noBody()).build());

		assertThat(response.statusCode()).isEqualTo(403);
		assertThat(response.body()).contains("Доступ запрещён", "/css/fileshare.css");
	}

	@Test
	void rendersTheNotFoundPageForAnUnknownResource() throws IOException, InterruptedException {
		HttpResponse<String> response = send(request("/css/missing-file-for-error-test.css").GET().build());

		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.body()).contains("Страница не найдена", "/css/fileshare.css");
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Accept", "text/html");
	}

	private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
		try (HttpClient client = HttpClient.newHttpClient()) {
			return client.send(request, HttpResponse.BodyHandlers.ofString());
		}
	}
}
