package ru.novokshon.FileShare.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.novokshon.FileShare.users.AccountPrincipal;
import ru.novokshon.FileShare.users.UserService;

import java.io.IOException;

/** Завершает сессию пользователя после блокировки или удаления его учётной записи. */
final class EnabledAccountFilter extends OncePerRequestFilter {
    private final UserService users;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    EnabledAccountFilter(UserService users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && (!(authentication.getPrincipal() instanceof AccountPrincipal account)
                || !users.isEnabled(account.accountId()))) {
            logout.logout(request, response, authentication);
            response.sendRedirect(request.getContextPath() + "/login?blocked");
            return;
        }
        chain.doFilter(request, response);
    }
}
