package ru.novokshon.FileShare.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.novokshon.FileShare.files.FileService;
import ru.novokshon.FileShare.users.UserService;

import java.security.Principal;
import java.util.UUID;

@Controller
@RequestMapping("/admin")
class AdminController {
    private final UserService users;
    private final FileService files;

    AdminController(UserService users, FileService files) {
        this.users = users;
        this.files = files;
    }

    @GetMapping
    String index() {
        return "redirect:/admin/users";
    }

    @GetMapping("/users")
    String users(Principal principal, Model model) {
        model.addAttribute("accounts", users.listAccounts());
        model.addAttribute("currentUsername", principal.getName());
        return "admin/users";
    }

    @PostMapping("/users/{id}/status")
    String setStatus(@PathVariable long id, @RequestParam boolean enabled, Principal principal,
                     RedirectAttributes redirect) {
        users.setEnabled(id, enabled, principal.getName());
        redirect.addFlashAttribute("message", enabled ? "Учётная запись разблокирована." : "Учётная запись заблокирована.");
        return "redirect:/admin/users";
    }

    @GetMapping("/files")
    String files(Model model) {
        model.addAttribute("files", files.listAll());
        return "admin/files";
    }

    @PostMapping("/files/{id}/delete")
    String delete(@PathVariable UUID id, RedirectAttributes redirect) {
        files.deleteAny(id);
        redirect.addFlashAttribute("message", "Файл и его ссылки удалены.");
        return "redirect:/admin/files";
    }
}
