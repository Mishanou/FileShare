package ru.novokshon.FileShare.users;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Обрабатывает регистрацию и открывает сессию для новой учётной записи. */
@Controller
public class RegistrationController {

    private final UserService userService;

    /**
     * Создаёт контроллер регистрации.
     * @param userService сервис учётных записей
     */
    public RegistrationController(UserService userService) {
        this.userService = userService;
    }

    /** {@return представление формы регистрации} */
    @GetMapping("/register")
    public String showRegistrationForm() {
        return "users/register";
    }

    /**
     * Регистрирует пользователя и выполняет вход в новой сессии.
     * @param username логин, введённый пользователем
     * @param password пароль, введённый пользователем
     * @param request запрос, используемый для смены текущей сессии
     * @param model данные для повторного отображения формы после ошибки проверки
     * @return перенаправление на главную страницу или представление формы с ошибкой
     * @throws ServletException если контейнер сервлетов не может сменить аутентификацию
     */
    @PostMapping("/register")
    public String processRegistration(@RequestParam(defaultValue = "") String username,
                                      @RequestParam(defaultValue = "") String password,
                                      HttpServletRequest request, Model model) throws ServletException {
        String login;
        try {
            login = userService.register(username, password);
        } catch (UserService.RegistrationException exception) {
            model.addAttribute("error", exception.getMessage());
            model.addAttribute("username", username);
            return "users/register";
        }

        request.logout();
        request.login(login, password);
        return "redirect:/";
    }
}
