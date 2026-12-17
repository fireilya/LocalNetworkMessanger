package ru.PerminovIlya.LocalNetworkMessanger.controllers;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.PerminovIlya.LocalNetworkMessanger.entities.Attachment;
import ru.PerminovIlya.LocalNetworkMessanger.entities.enums.AttachmentType;
import ru.PerminovIlya.LocalNetworkMessanger.exceptions.ResourceNotFoundException;
import ru.PerminovIlya.LocalNetworkMessanger.repository.AttachmentRepository;
import ru.PerminovIlya.LocalNetworkMessanger.services.ChatAccessService;
import ru.PerminovIlya.LocalNetworkMessanger.services.FileStorageService;
import ru.PerminovIlya.LocalNetworkMessanger.services.IUserService;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
public class FileController {
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final ChatAccessService chatAccessService;
    private final IUserService userService;

    public FileController(
            AttachmentRepository attachmentRepository,
            FileStorageService fileStorageService,
            ChatAccessService chatAccessService,
            IUserService userService) {
        this.attachmentRepository = attachmentRepository;
        this.fileStorageService = fileStorageService;
        this.chatAccessService = chatAccessService;
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@PathVariable UUID id, Principal principal) {
        var attachment = getAccessibleAttachment(id, principal);
        return serve(
                attachment.getPath(),
                attachment.getContentType(),
                attachment.getName(),
                attachment.getDataSizeBytes(),
                attachment.getType() != AttachmentType.FILE);
    }

    @GetMapping("/{id}/thumbnail")
    public ResponseEntity<Resource> thumbnail(@PathVariable UUID id, Principal principal) {
        var attachment = getAccessibleAttachment(id, principal);
        if (attachment.getThumbnailPath() == null)
            throw new ResourceNotFoundException("Thumbnail not found");
        return serve(attachment.getThumbnailPath(), "image/jpeg", attachment.getName(), -1, true);
    }

    private Attachment getAccessibleAttachment(UUID id, Principal principal) {
        var attachment = attachmentRepository.findByIdWithMessageAndChat(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
        var user = userService.getUserByLogin(principal.getName());
        chatAccessService.checkReadAccess(attachment.getMessage().getChat(), user);
        return attachment;
    }

    private ResponseEntity<Resource> serve(
            String path,
            String contentType,
            String name,
            long sizeBytes,
            boolean inline) {
        var resource = fileStorageService.load(path);
        var disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(name, StandardCharsets.UTF_8)
                .build();
        var builder = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString());
        if (sizeBytes >= 0)
            builder.contentLength(sizeBytes);
        return builder.body(resource);
    }
}