package ru.novokshon.FileShare.sharing;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.novokshon.FileShare.auth.NavigationModel;

import java.security.Principal;
import java.util.UUID;

/** Обслуживает управление ссылками, список доступных получателю файлов и скачивание по токену. */
@Controller
class SharingController {
    private final ShareService sharing;

    SharingController(ShareService sharing) {
        this.sharing = sharing;
    }

    @GetMapping("/files/{fileId}/links")
    String links(@PathVariable UUID fileId, Principal principal, Model model) {
        model.addAttribute("fileLinks", sharing.listOwned(fileId, principal.getName()));
        model.addAttribute("recipients", sharing.listRecipients());
        model.addAttribute("downloadBase", ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/download/").build().toUriString());
        return "sharing/links";
    }

    @PostMapping("/files/{fileId}/links")
    String create(@PathVariable UUID fileId, @RequestParam(defaultValue = "") String recipient,
                  @RequestParam(defaultValue = "") String validForHours, Principal principal,
                  RedirectAttributes redirect) {
        try {
            sharing.create(fileId, principal.getName(), recipient, validForHours);
            redirect.addFlashAttribute("message", "Ссылка создана.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
            redirect.addFlashAttribute("recipient", recipient);
            redirect.addFlashAttribute("validForHours", validForHours);
        }
        return "redirect:/files/{fileId}/links";
    }

    @PostMapping("/files/{fileId}/links/{token}/revoke")
    String revoke(@PathVariable UUID fileId, @PathVariable UUID token, Principal principal,
                  RedirectAttributes redirect) {
        sharing.revoke(fileId, token, principal.getName());
        redirect.addFlashAttribute("message", "Ссылка отозвана.");
        return "redirect:/files/{fileId}/links";
    }

    @GetMapping("/shared")
    String shared(Principal principal, Model model) {
        model.addAttribute("sharedFiles", sharing.listAvailable(principal.getName()));
        return "sharing/available";
    }

    @GetMapping("/download/{token}")
    ResponseEntity<Resource> download(@PathVariable String token, Principal principal, HttpServletRequest request) {
        UUID id;
        try {
            id = UUID.fromString(token);
        } catch (IllegalArgumentException exception) {
            throw LinkUnavailableException.invalid();
        }
        return sharing.download(id, principal.getName(), request.getMethod().equals("GET")).response();
    }

    @ExceptionHandler(LinkUnavailableException.class)
    ModelAndView unavailableLink(LinkUnavailableException exception, HttpServletRequest request) {
        ModelAndView view = new ModelAndView("sharing/unavailable");
        view.setStatus(exception.getStatusCode());
        view.addObject("explanation", exception.getReason());
        view.addObject("viewer", NavigationModel.forRequest(request));
        return view;
    }
}
