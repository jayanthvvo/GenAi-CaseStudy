package com.example.demo.service;

import com.example.demo.exception.BadRequestException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean mailEnabled;
    private final String fromEmail;
    private final int codeExpirationMinutes;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.enabled:true}") boolean mailEnabled,
            @Value("${spring.mail.username:no-reply@cityreporter.local}") String fromEmail,
            @Value("${app.verification.code-expiration-minutes:10}") int codeExpirationMinutes) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailEnabled = mailEnabled;
        this.fromEmail = fromEmail;
        this.codeExpirationMinutes = codeExpirationMinutes;
    }

    public void sendRegistrationVerificationCode(String toEmail, String fullName, String code) {
        String safeName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Resident";
        String subject = "CityReporter - Verify Your Email Address";
        String textBody = String.format(
                "Hello %s,%n%n"
                        + "Thank you for registering with CityReporter (Bengaluru Civic Resolution Platform).%n%n"
                        + "Your 6-digit email verification code is: %s%n%n"
                        + "This code will expire in %d minutes.%n"
                        + "If you did not request this registration, you can safely ignore this email.%n",
                safeName, code, codeExpirationMinutes
        );
        String htmlBody = buildHtmlTemplate(
                "Verify Your Email Address",
                safeName,
                "Thank you for registering with <strong>CityReporter</strong>. Enter the verification code below to activate your resident account:",
                code
        );
        dispatchEmail(toEmail, subject, textBody, htmlBody);
    }

    public void sendPasswordResetCode(String toEmail, String fullName, String code) {
        String safeName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "User";
        String subject = "CityReporter - Password Reset Verification Code";
        String textBody = String.format(
                "Hello %s,%n%n"
                        + "We received a request to reset your CityReporter account password.%n%n"
                        + "Your 6-digit password reset code is: %s%n%n"
                        + "This code will expire in %d minutes.%n"
                        + "If you did not request a password reset, please ignore this email and keep your password safe.%n",
                safeName, code, codeExpirationMinutes
        );
        String htmlBody = buildHtmlTemplate(
                "Password Reset Code",
                safeName,
                "We received a request to reset your <strong>CityReporter</strong> password. Enter the code below along with your new password:",
                code
        );
        dispatchEmail(toEmail, subject, textBody, htmlBody);
    }

    protected void dispatchEmail(String toEmail, String subject, String textBody, String htmlBody) {
        if (!mailEnabled) {
            log.info("Mail dispatch disabled (test/offline mode) for recipient={}, subject={}", toEmail, subject);
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new BadRequestException("Email delivery service is not configured on the server.");
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            try {
                helper.setFrom(new InternetAddress(fromEmail, "CityReporter Platform", StandardCharsets.UTF_8.name()));
            } catch (UnsupportedEncodingException e) {
                helper.setFrom(fromEmail);
            }
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(textBody, htmlBody);
            mailSender.send(mimeMessage);
            log.info("Verification email dispatched to {} ({})", toEmail, subject);
        } catch (MailException | MessagingException ex) {
            log.error("Failed to send SMTP email to {}: {}", toEmail, ex.getMessage(), ex);
            throw new BadRequestException("Unable to send verification email at the moment. Please try again shortly.");
        }
    }

    private String buildHtmlTemplate(String heading, String name, String introHtml, String code) {
        return """
                <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; max-width: 520px; margin: 0 auto; padding: 24px; color: #18181b; background: #ffffff; border: 1px solid #e4e4e7; border-radius: 12px;">
                  <div style="font-size: 12px; font-weight: 600; letter-spacing: 0.06em; text-transform: uppercase; color: #71717a; margin-bottom: 8px;">CityReporter &bull; Bengaluru</div>
                  <h2 style="margin: 0 0 12px; font-size: 20px; color: #09090b;">%s</h2>
                  <p style="margin: 0 0 14px; font-size: 14px; line-height: 1.6; color: #3f3f46;">Hello %s,</p>
                  <p style="margin: 0 0 18px; font-size: 14px; line-height: 1.6; color: #3f3f46;">%s</p>
                  <div style="background: #f4f4f5; border: 1px solid #e4e4e7; border-radius: 10px; padding: 16px; text-align: center; margin: 20px 0;">
                    <div style="font-size: 28px; font-weight: 700; letter-spacing: 0.3em; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; color: #09090b;">%s</div>
                  </div>
                  <p style="margin: 0; font-size: 12px; line-height: 1.5; color: #71717a;">This verification code expires in %d minutes. For your security, never share this code with anyone.</p>
                </div>
                """.formatted(
                escapeHtml(heading),
                escapeHtml(name),
                introHtml,
                escapeHtml(code),
                codeExpirationMinutes
        );
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
