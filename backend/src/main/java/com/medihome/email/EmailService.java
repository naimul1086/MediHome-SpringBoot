package com.medihome.email;

import com.medihome.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties properties;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, AppProperties properties) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
    }

    public boolean isMailConfigured() {
        return properties.getMail().isEnabled() && mailSenderProvider.getIfAvailable() != null;
    }

    public boolean sendVerificationEmail(String toEmail, String userName, String code) {
        String html = """
            <html>
              <body style="font-family: Arial, sans-serif; background-color: #f4f4f4; padding: 20px;">
                <div style="max-width: 600px; margin: auto; background: #fff; padding: 30px; border-radius: 10px; box-shadow: 0 0 10px rgba(0,0,0,0.1);">
                  <h2 style="color: #333;">Hello %s,</h2>
                  <p style="font-size: 16px; color: #555;">
                    This is your verification code from <strong>MediHome</strong>.
                    Please enter this code to confirm your account:
                  </p>
                  <h1 style="text-align: center; letter-spacing: 4px; background: #0d6efd; color: #fff; padding: 15px 0; border-radius: 5px;">%s</h1>
                  <p style="font-size: 14px; color: #777; margin-top: 20px;">
                    This code is valid for 10 minutes.<br>
                    &copy; %d MediHome. All rights reserved.
                  </p>
                </div>
              </body>
            </html>
            """.formatted(escapeHtml(userName), escapeHtml(code), Year.now().getValue());

        return sendHtml("MediHome Verification Code", toEmail, html, "verification code=" + code, true);
    }

    public void sendOrderConfirmationEmail(String toEmail, String userName, List<Long> orderIds, BigDecimal totalAmount) {
        String ids = orderIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
        String html = """
            <html>
              <body style="font-family: Arial, sans-serif; background-color: #f4f4f4; padding: 20px;">
                <div style="max-width: 600px; margin: auto; background: #fff; padding: 30px; border-radius: 10px;">
                  <h2>Hello %s,</h2>
                  <p>Thank you for your order! We have received your order successfully.</p>
                  <p><strong>Order ID(s):</strong> %s</p>
                  <p><strong>Total Amount:</strong> BDT %s</p>
                  <p>We will notify you once your order is shipped.</p>
                  <p>&copy; %d MediHome. All rights reserved.</p>
                </div>
              </body>
            </html>
            """.formatted(escapeHtml(userName), escapeHtml(ids), totalAmount.toPlainString(), Year.now().getValue());

        sendHtml("MediHome - Order Confirmation", toEmail, html, "orderIds=" + ids + ", total=" + totalAmount, false);
    }

    private boolean sendHtml(String subject, String toEmail, String html, String logContext, boolean throwOnSmtpError) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (!properties.getMail().isEnabled() || sender == null) {
            log.info("[MAIL LOG - PREVIEW MODE] To={} Subject='{}' ({})", toEmail, subject, logContext);
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(properties.getMail().getFrom());
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            sender.send(message);
            return true;
        } catch (MessagingException | org.springframework.mail.MailException e) {
            log.warn("Failed to send email to {}: {}", toEmail, e.getMessage());
            if (throwOnSmtpError) {
                throw new com.medihome.exception.BadRequestException("Unable to send verification email. Please check mail settings.");
            }
            return false;
        }
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
