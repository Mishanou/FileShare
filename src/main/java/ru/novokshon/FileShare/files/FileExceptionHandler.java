package ru.novokshon.FileShare.files;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import ru.novokshon.FileShare.auth.NavigationModel;

@ControllerAdvice
class FileExceptionHandler {
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
    String uploadLimitExceeded(HttpServletRequest request, Model model) {
        model.addAttribute("viewer", NavigationModel.forRequest(request));
        return "files/upload-limit";
    }

    @ExceptionHandler(FileService.FileMissingException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String missingFile(HttpServletRequest request, Model model) {
        model.addAttribute("viewer", NavigationModel.forRequest(request));
        return "files/missing";
    }
}
