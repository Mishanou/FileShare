package ru.novokshon.FileShare.users;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Показывает настройки учётной записи и принимает подтверждение её удаления. */
@Controller
class AccountController {
    private final AccountDeletionService deletion;

    AccountController(AccountDeletionService deletion) {
        this.deletion = deletion;
    }

    @GetMapping("/account")
    String account() {
        return "users/account";
    }

    @PostMapping("/account/delete")
    String delete(@AuthenticationPrincipal AccountPrincipal account, @RequestParam(defaultValue = "") String password,
                  HttpServletRequest request, RedirectAttributes redirect) throws ServletException {
        try {
            deletion.deleteOwn(account.accountId(), password);
        } catch (AccountDeletionService.DeletionRejectedException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
            return "redirect:/account";
        }
        request.logout();
        return "redirect:/login?deleted";
    }
}
