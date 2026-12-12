package com.medihome.controller;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.service.ContactService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping("/contact")
    public ResponseEntity<Map<String, Object>> submitContact(@Valid @RequestBody CustomerFeatureDtos.ContactRequest req) {
        contactService.saveContactMessage(req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Your message has been sent successfully!"
        ));
    }

    @PostMapping("/newsletter/subscribe")
    public ResponseEntity<Map<String, Object>> subscribe(@Valid @RequestBody CustomerFeatureDtos.NewsletterRequest req) {
        contactService.subscribeNewsletter(req);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Thank you for subscribing to our newsletter!"
        ));
    }
}
