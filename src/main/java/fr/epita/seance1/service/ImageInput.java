package fr.epita.seance1.service;

import org.springframework.util.MimeType;

public record ImageInput(MimeType mimeType, byte[] content) {
}
