package ru.novokshon.FileShare.files;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import ru.novokshon.FileShare.auth.NavigationModel;

/** Выбирает страницу ошибки файловой операции и сохраняет соответствующий статус HTTP. */
@ControllerAdvice
class FileExceptionHandler {
    private final FileUploadLimit limit;

    FileExceptionHandler(FileUploadLimit limit) {
        this.limit = limit;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ModelAndView uploadLimitExceeded(HttpServletRequest request) {
        ModelAndView view = new ModelAndView("files/upload-limit", HttpStatus.CONTENT_TOO_LARGE);
        view.addObject("viewer", NavigationModel.forRequest(request));
        view.addObject("uploadLimit", limit.description());
        return view;
    }

    @ModelAttribute
    void addUploadLimitForContainerError(HttpServletRequest request, Model model) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (Integer.valueOf(HttpStatus.CONTENT_TOO_LARGE.value()).equals(status)) {
            model.addAttribute("uploadLimit", limit.description());
        }
    }

    @ExceptionHandler(FileService.FileMissingException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String missingFile(HttpServletRequest request, Model model) {
        model.addAttribute("viewer", NavigationModel.forRequest(request));
        return "files/missing";
    }
}
