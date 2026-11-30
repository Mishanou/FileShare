package ru.novokshon.FileShare.auth;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Обслуживает страницу входа и главную страницу вошедшего пользователя. */
@Controller
public class AuthenticationController {
    /** {@return представление формы входа} */
    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    /** {@return представление главной страницы для вошедшего пользователя} */
    @GetMapping("/")
    public String home() {
        return "auth/home";
    }
}
