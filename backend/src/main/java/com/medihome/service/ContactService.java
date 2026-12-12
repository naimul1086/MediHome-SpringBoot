package com.medihome.service;

import com.medihome.dto.CustomerFeatureDtos;
import com.medihome.entity.ContactMessage;
import com.medihome.entity.NewsletterSubscriber;
import com.medihome.exception.BadRequestException;
import com.medihome.repository.ContactMessageRepository;
import com.medihome.repository.NewsletterSubscriberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    private final ContactMessageRepository contactRepository;
    private final NewsletterSubscriberRepository newsletterRepository;

    public ContactService(
            ContactMessageRepository contactRepository,
            NewsletterSubscriberRepository newsletterRepository
    ) {
        this.contactRepository = contactRepository;
        this.newsletterRepository = newsletterRepository;
    }

    @Transactional
    public void saveContactMessage(CustomerFeatureDtos.ContactRequest req) {
        ContactMessage msg = new ContactMessage();
        msg.setName(req.name().trim());
        msg.setEmail(req.email().trim().toLowerCase());
        msg.setPhone(req.phone());
        msg.setSubject(req.subject());
        msg.setMessage(req.message().trim());
        msg.setNewsletter(req.newsletter());
        contactRepository.save(msg);

        if (req.newsletter() && !newsletterRepository.existsByEmailIgnoreCase(msg.getEmail())) {
            NewsletterSubscriber sub = new NewsletterSubscriber();
            sub.setEmail(msg.getEmail());
            newsletterRepository.save(sub);
        }
    }

    @Transactional
    public void subscribeNewsletter(CustomerFeatureDtos.NewsletterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (newsletterRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("This email is already subscribed");
        }
        NewsletterSubscriber sub = new NewsletterSubscriber();
        sub.setEmail(email);
        newsletterRepository.save(sub);
    }
}
