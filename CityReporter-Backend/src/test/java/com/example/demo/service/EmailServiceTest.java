package com.example.demo.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class EmailServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void testSendRegistrationAndResetEmailsDispatchMimeMessageWithOtp() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        Session mailSession = Session.getInstance(new Properties());
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(mailSession));

        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        EmailService emailService = new EmailService(provider, true, "venkateshav870@gmail.com", 10);

        emailService.sendRegistrationVerificationCode("citizen@example.com", "Asha Rao", "482913");
        emailService.sendPasswordResetCode("citizen@example.com", "Asha Rao", "739204");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(2)).send(captor.capture());

        MimeMessage regMsg = captor.getAllValues().get(0);
        assertEquals("CityReporter - Verify Your Email Address", regMsg.getSubject());
        assertEquals("citizen@example.com", regMsg.getAllRecipients()[0].toString());
        assertTrue(extractText(regMsg).contains("482913"));

        MimeMessage resetMsg = captor.getAllValues().get(1);
        assertEquals("CityReporter - Password Reset Verification Code", resetMsg.getSubject());
        assertTrue(extractText(resetMsg).contains("739204"));
    }

    private String extractText(Object content) throws Exception {
        if (content instanceof MimeMessage msg) {
            return extractText(msg.getContent());
        }
        if (content instanceof String s) {
            return s;
        }
        if (content instanceof jakarta.mail.Multipart mp) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mp.getCount(); i++) {
                sb.append(extractText(mp.getBodyPart(i).getContent()));
            }
            return sb.toString();
        }
        return String.valueOf(content);
    }
}
