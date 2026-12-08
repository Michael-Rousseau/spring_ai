package fr.epita.seance1.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Map;

// A controller-local @ExceptionHandler would never fire: the multipart body is
// parsed before any handler is selected, so only advice sees this exception.
@ControllerAdvice
public class UploadLimitHandler {

    private final DataSize maxRequestSize;

    public UploadLimitHandler(@Value("${spring.servlet.multipart.max-request-size}") DataSize maxRequestSize) {
        this.maxRequestSize = maxRequestSize;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleUploadTooLarge() {
        String error = "Upload too large: images A and B together must stay under "
                + maxRequestSize.toMegabytes() + " MB.";
        return new ModelAndView("index", Map.of("error", error), HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
