package ru.novokshon.FileShare.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

/** Передаёт сведения об учётной записи в общую навигацию веб-страниц. */
@ControllerAdvice
public class NavigationModel {
    @ModelAttribute("viewer")
    Viewer viewer(HttpServletRequest request) {
        return forRequest(request);
    }

    /**
     * Получает из запроса сведения о вошедшем пользователе и его роли администратора.
     * @param request текущий запрос к сервлету
     * @return сведения об учётной записи или {@code null} для гостя
     */
    public static Viewer forRequest(HttpServletRequest request) {
        Principal principal = request.getUserPrincipal();
        return principal == null ? null : new Viewer(principal.getName(), request.isUserInRole("ADMIN"));
    }

    /**
     * Данные учётной записи для отображения навигации.
     * @param username текущий логин
     * @param admin есть ли у учётной записи роль администратора
     */
    public record Viewer(String username, boolean admin) {
    }
}
