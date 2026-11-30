package ru.novokshon.FileShare.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

@ControllerAdvice
public class NavigationModel {
    @ModelAttribute("viewer")
    Viewer viewer(HttpServletRequest request) {
        return forRequest(request);
    }

    public static Viewer forRequest(HttpServletRequest request) {
        Principal principal = request.getUserPrincipal();
        return principal == null ? null : new Viewer(principal.getName(), request.isUserInRole("ADMIN"));
    }

    public record Viewer(String username, boolean admin) {
    }
}
