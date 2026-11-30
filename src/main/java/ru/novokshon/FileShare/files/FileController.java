package ru.novokshon.FileShare.files;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.UUID;

/** Обрабатывает просмотр списка файлов пользователя, загрузку, скачивание и удаление. */
@Controller
@RequestMapping("/files")
class FileController {
    private final FileService files;
    private final FileUploadLimit limit;

    FileController(FileService files, FileUploadLimit limit) {
        this.files = files;
        this.limit = limit;
    }

    @GetMapping
    String list(Principal principal, Model model) {
        model.addAttribute("files", files.listOwned(principal.getName()));
        model.addAttribute("uploadLimit", limit.description());
        return "files/list";
    }

    @PostMapping
    String upload(@RequestParam(required = false) MultipartFile file, Principal principal, RedirectAttributes redirect) {
        try {
            if (file == null) {
                throw new IllegalArgumentException("Выберите файл для загрузки.");
            }
            files.upload(principal.getName(), file);
            redirect.addFlashAttribute("message", "Файл загружен.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
        }
        return "redirect:/files";
    }

    @GetMapping("/{id}/download")
    ResponseEntity<Resource> download(@PathVariable UUID id, Principal principal, HttpServletRequest request) {
        return files.downloadOwned(id, principal.getName(), request.getMethod().equals("GET")).response();
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable UUID id, Principal principal, RedirectAttributes redirect) {
        files.deleteOwned(id, principal.getName());
        redirect.addFlashAttribute("message", "Файл и его ссылки удалены.");
        return "redirect:/files";
    }
}
