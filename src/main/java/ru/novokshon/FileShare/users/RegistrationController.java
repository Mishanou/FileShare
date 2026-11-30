package ru.novokshon.FileShare.users;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class RegistrationController {

    private final UserService userService;

    public RegistrationController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/register")
    public String showRegistrationForm() {
        return "users/register";
    }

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
